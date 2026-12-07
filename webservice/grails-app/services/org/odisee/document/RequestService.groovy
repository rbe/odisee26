/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 *
 * rbe, 16.03.17, 19:52
 */
package org.odisee.document

import groovy.xml.slurpersupport.GPathResult
import org.odisee.api.OdiseeException
import org.odisee.io.FileHelper
import org.odisee.io.OdiseePath
import org.odisee.ooo.connection.OdiseeServerException
import org.odisee.ooo.connection.OdiseeServerRuntimeException
import org.odisee.xml.XmlHelper
import org.odisee.shared.OdiseeConstant
import org.odisee.ooo.connection.OfficeConnectionFactory
import groovy.xml.XmlUtil
import org.springframework.beans.factory.InitializingBean

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

class RequestService implements InitializingBean {

    static scope = 'singleton'

    private OfficeConnectionFactory officeConnectionFactory

    private final OdiinstReloader odiinstReloader = new OdiinstReloader()

    synchronized OfficeConnectionFactory getOfficeConnectionFactory() {
        refreshPool()
        officeConnectionFactory
    }

    /**
     * Read {@code etc/odiinst} again. A changed file replaces the pool in this JVM.
     */
    @Override
    void afterPropertiesSet() {
        refreshPool()
    }

    synchronized void refreshPool() {
        final Path odiinstPath = OdiseePath.ODISEE_HOME.resolve(OdiseePath.S_ETC_ODIINST)
        if (!Files.exists(odiinstPath)) {
            throw new OdiseeServerRuntimeException(
                    'Cannot setup Office connection factory, please check instance configuration',
                    new OdiseeServerException('No odiinst found'))
        }
        final BasicFileAttributes attributes = odiinstReloader.changed(odiinstPath)
        if (attributes == null) {
            return
        }
        final String text = odiinstPath.toFile().getText(OdiseeConstant.S_UTF8)
        final Map groups
        try {
            groups = odiinstReloader.update(text)
        } catch (e) {
            throw new OdiseeServerRuntimeException(
                    'Cannot setup Office connection factory, please check instance configuration', e)
        }
        if (groups == null) {
            odiinstReloader.markSeen(attributes)
            return
        }
        try {
            officeConnectionFactory = OfficeConnectionFactory.load(groups)
            odiinstReloader.markApplied(text)
            odiinstReloader.markSeen(attributes)
        } catch (e) {
            throw new OdiseeServerRuntimeException(
                    'Cannot setup Office connection factory, please check instance configuration', e)
        }
    }

    /**
     * Extract a single XML request and save it to file (a Odisee XML request can contain more than one request).
     * @param requestNumber Request# to work with, -1 is the whole file.
     * @return File Reference to generated XML file.
     */
    Path extractRequestAndSaveToDisk(final Map arg, final int requestNumber) {
        final Path requestXMLFile
        final String xmlString
        // Make XML string
        if (requestNumber == OdiseeConstant.MINUS_ONE) {
            final Path requestDir = (Path) arg.requestDir
            requestXMLFile = requestDir.resolve("${arg.uniqueRequestId}.xml" as String)
            xmlString = XmlUtil.serialize(arg.xml)
        } else {
            // Just save active request including <odisee> element
            final String filename = String.format('%s_%d.xml', arg.uniqueRequestId, requestNumber)
            final Path documentDir = (Path) arg.documentDir
            requestXMLFile = documentDir.resolve(filename)
            def active = arg.xml.request[requestNumber]
            if (active instanceof GPathResult) {
                xmlString = XmlHelper.asString((GPathResult) active)
            } else if (active instanceof org.w3c.dom.Node) {
                xmlString = XmlHelper.asString((org.w3c.dom.Node) active)
            } else {
                throw new OdiseeException('Cannot read request XML', OdiseeException.BAD_REQUEST)
            }
        }
        Files.createDirectories(requestXMLFile.parent)
        FileHelper.writeUTF8(requestXMLFile, xmlString)
        requestXMLFile
    }

    /**
     * Write the XML of the active request into the request folder, if the folder stays after the response.
     * @return the file, or null when nothing was written
     */
    Path saveActiveRequest(final Map arg) {
        arg.keepRequestFiles ? extractRequestAndSaveToDisk(arg, (int) arg.activeIndex) : null
    }

    /**
     * The active request as {@code OdiseeXmlCategory} reads it: an {@code odisee} element with that one request.
     * It is built for each request, because {@code TemplateService} writes the template path into the element first.
     */
    static GPathResult requestTree(final Map arg) {
        if (arg.xml instanceof GPathResult) {
            return (GPathResult) arg.xml
        }
        XmlHelper.toGPath('odisee', activeRequest((org.w3c.dom.Element) arg.xml, (int) arg.activeIndex))
    }

    private static org.w3c.dom.Element activeRequest(final org.w3c.dom.Element odisee, final int index) {
        int seen = 0
        org.w3c.dom.Node child = odisee.firstChild
        while (child != null) {
            if (child instanceof org.w3c.dom.Element && ('request' == child.localName || 'request' == child.nodeName)) {
                if (seen == index) {
                    return (org.w3c.dom.Element) child
                }
                seen++
            }
            child = child.nextSibling
        }
        throw new OdiseeException("Request ${index} does not exist", OdiseeException.BAD_REQUEST)
    }

    /**
     * Process the active request and set arg.result.
     */
    void processSingleRequest(final Map arg) {
        saveActiveRequest(arg)
        final OfficeConnectionFactory factory = getOfficeConnectionFactory()
        final int active = (int) arg.activeIndex
        // A tree from a parsed element holds only the active request, so its number is 0.
        final int number = arg.xml instanceof GPathResult ? active : 0
        arg.result = OdiseeXmlCategory.toDocument(requestTree(arg), factory, number, [dryRun: arg.dryRun == true])
        if (!arg.dryRun && !arg.result) {
            log.error "${arg.uniqueRequestId}/${active}:" +
                    " Got no result, maybe all instances in the requested group are unwilling to perform?"
        }
    }

}
