/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 *
 * rbe, 02.02.15, 18:35
 */
package org.odisee.document

import groovy.xml.dom.DOMCategory
import org.odisee.api.OdiseeException
import org.odisee.io.TenantPaths
import org.odisee.shared.OdiseeConstant
import org.w3c.dom.Element

import java.nio.file.Files
import java.nio.file.Path
import java.security.Principal

class OdiseeService {

    static scope = 'singleton'

    TemplateService templateService

    RequestService requestService

    StorageService storageService

    PostProcessService postProcessService

    /**
     * Generate a document using document service and OOo service.
     * @param arg Map: xml: an XML request (see request.xsd in Odisee).
     * @return List with generated OooDocument instance(s).
     */
    List<Document> generateDocument(final Principal principal, final Element xml) {
        generateDocument(principal, xml, false, null)
    }

    /**
     * A dry run resolves instructions and does not leave a file under the user's output directory.
     */
    List<Document> generateDocument(final Principal principal, final Element xml, final boolean dryRun) {
        generateDocument(principal, xml, dryRun, null)
    }

    /**
     * {@code requestId} is the directory under the user's output. A job uses its id so the file stays with that job.
     */
    List<Document> generateDocument(final Principal principal, final Element xml, final boolean dryRun, final String requestId) {
        if (principal == null || principal.name == null || principal.name.trim().isEmpty()) {
            throw new OdiseeException('Authentication required', OdiseeException.UNAUTHORIZED)
        }
        String user = TenantPaths.requireUserName(principal.name)
        Map<String, Object> arg = RequestContext.create()
        arg.uniqueRequestId = requestId ?: UUID.randomUUID().toString()
        arg.dryRun = dryRun
        arg.principal = principal
        arg.xml = xml
        Path scratch = null
        boolean cleanupRequestDir = !dryRun && requestId == null && !archiveFiles(xml)
        try {
            if (dryRun) {
                scratch = Files.createTempDirectory('odisee-dry-run')
                arg.requestDir = scratch
            } else {
                arg.requestDir = TenantPaths.outputDir(user).resolve(arg.uniqueRequestId.toString())
                Files.createDirectories(arg.requestDir)
            }
            // The request XML is a file only where the request folder stays: an archive or a job.
            arg.keepRequestFiles = !dryRun && !cleanupRequestDir
            if (arg.keepRequestFiles) {
                requestService.extractRequestAndSaveToDisk(arg, OdiseeConstant.MINUS_ONE)
            }
            use(DOMCategory) {
                arg.xml.'request'.eachWithIndex { request, i ->
                    arg.activeIndex = i
                    if (i > 0) RequestContext.resetForNextRequest(arg)
                    arg.dryRun = dryRun
                    templateService.extractTemplateFromRequest(arg)
                    templateService.copyTemplateToRequest(arg)
                    templateService.checkPaths(arg)
                    requestService.processSingleRequest(arg)
                    if (!dryRun) {
                        arg.result.output.each { file ->
                            if (!arg.document) arg.document = []
                            arg.document << storageService.createDocument(data: file)
                        }
                        // A merged PDF follows the generated one. HTTP and a job return the last document.
                        postProcessService.postProcessRequest(arg)
                    }
                }
            }
            if (!dryRun) {
                postProcessService.postProcessOdisee(arg)
            }
            log.info "Generated ${arg.document?.size() ?: 0} document(s)"
            dryRun ? [] : arg.document
        } finally {
            if (scratch != null) {
                deleteTree(scratch)
            } else if (cleanupRequestDir && arg.requestDir instanceof Path) {
                deleteTree((Path) arg.requestDir)
            }
        }
    }

    static boolean archiveFiles(final Element xml) {
        if (xml == null) {
            return false
        }
        org.w3c.dom.Node req = xml.firstChild
        while (req != null) {
            if (req instanceof Element && ('request' == req.localName || 'request' == req.nodeName)) {
                org.w3c.dom.Node child = req.firstChild
                while (child != null) {
                    if (child instanceof Element && ('archive' == child.localName || 'archive' == child.nodeName)) {
                        String files = ((Element) child).getAttribute('files')?.trim()
                        if ('true'.equalsIgnoreCase(files) || '1' == files) {
                            return true
                        }
                    }
                    child = child.nextSibling
                }
            }
            req = req.nextSibling
        }
        false
    }

    private static void deleteTree(final Path root) {
        if (root == null || !Files.exists(root)) {
            return
        }
        Files.walk(root).withCloseable { stream ->
            stream.sorted(Comparator.reverseOrder()).each { Path p ->
                Files.deleteIfExists(p)
            }
        }
    }

}
