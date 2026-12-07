/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import groovy.util.logging.Slf4j
import org.odisee.api.OdiseeException
import org.odisee.io.SafePaths
import org.odisee.io.TenantPaths
import org.odisee.ooo.connection.OdiseeServerException
import org.w3c.dom.Element
import org.xml.sax.SAXException

import java.nio.file.Files
import java.nio.file.Path
import java.security.Principal
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory

/**
 * Accepts a job, runs generation off the request thread, and stores the result
 * in the caller's job file. The callback is posted only when its host
 * is on the server allow-list.
 */
@Slf4j
class JobService {

    static scope = 'singleton'

    OdiseeService odiseeService

    ObjectStorage objectStorage

    Executor executor

    CallbackPoster.Resolver callbackResolver = CallbackPoster.SYSTEM_RESOLVER

    Closure poster = { URI uri, String body -> CallbackPoster.post(uri, body, callbackResolver) }

    private final ExecutorService pool = Executors.newCachedThreadPool({ Runnable runnable ->
        Thread thread = new Thread(runnable, 'odisee-job')
        thread.daemon = true
        thread
    } as ThreadFactory)

    JobService() {
        executor = pool
    }

    String submit(Principal principal, Element xml, String callback) {
        String user = TenantPaths.requireUserName(principal?.name)
        String id = UUID.randomUUID().toString()
        JobStore.create(user, id, callback)
        Principal caller = principal
        Element body = xml
        executor.execute {
            deleteExpiredJobs(user)
            execute(caller, id, body)
        }
        id
    }

    void execute(Principal principal, String id, Element xml) {
        String user = TenantPaths.requireUserName(principal?.name)
        JobStore.update(user, id, [status: 'running'])
        try {
            List<Document> documents = odiseeService.generateDocument(principal, xml, false, id)
            Document document = documents ? documents.last() : null
            if (document == null || document.bytes == null || document.bytes.length == 0) {
                JobStore.update(user, id, [
                        status           : 'failed',
                        failedInstruction: null,
                        file             : null,
                        filename         : null
                ])
            } else {
                String relative = writeFile(user, id, document)
                Delivery.StoredObject stored = null
                if (Delivery.mode(xml) != Delivery.STREAM) {
                    stored = Delivery.put(user, document, storage())
                }
                JobStore.update(user, id, [
                        status           : 'succeeded',
                        failedInstruction: null,
                        file             : relative,
                        filename         : document.filename,
                        bucket           : stored?.bucket,
                        key              : stored?.key
                ])
            }
        } catch (OdiseeException e) {
            JobStore.update(user, id, [
                    status           : 'failed',
                    failedInstruction: JobResponses.failedInstruction(e),
                    file             : null,
                    filename         : null
            ])
        } catch (OdiseeServerException | SAXException | IOException | GroovyRuntimeException | IllegalArgumentException | IllegalStateException e) {
            log.error("Job ${id} failed", e)
            JobStore.update(user, id, [
                    status           : 'failed',
                    failedInstruction: null,
                    file             : null,
                    filename         : null
            ])
        } finally {
            // An exception type that no clause names must not leave the job running for ever.
            if (JobStore.find(user, id)?.status == 'running') {
                JobStore.update(user, id, [
                        status           : 'failed',
                        failedInstruction: null,
                        file             : null,
                        filename         : null
                ])
            }
        }
        postCallback(user, id)
    }

    /**
     * A new job of a user is the moment to delete the old jobs of that user. A failure does not stop the new job.
     */
    private void deleteExpiredJobs(String user) {
        try {
            List<String> deleted = JobStore.deleteExpired(user, System.currentTimeMillis())
            if (deleted) {
                log.info("Deleted ${deleted.size()} job(s) of '${user}' older than ${JobStore.retentionDays()} day(s)")
            }
        } catch (IOException | OdiseeException e) {
            log.error("Could not delete old jobs of '${user}'", e)
        }
    }

    private void postCallback(String user, String id) {
        Map job = JobStore.find(user, id)
        String callback = job?.callback?.toString()
        if (!callback) {
            return
        }
        if (!CallbackAllowList.permits(user, callback)) {
            log.info("Job ${id} callback host is not on the allow-list for '${user}'")
            return
        }
        try {
            poster.call(new URI(callback), JobResponses.callbackBody(job))
        } catch (URISyntaxException | IOException | OdiseeException | IllegalArgumentException e) {
            log.error("Job ${id} callback failed", e)
        }
    }

    private ObjectStorage storage() {
        objectStorage ?: new S3ObjectStorage()
    }

    private static String writeFile(String user, String id, Document document) {
        String filename = SafePaths.requireSimpleName(document.filename ?: 'document.bin', 'document name')
        Path dir = TenantPaths.outputDir(user).resolve(id)
        Path dest = dir.resolve(filename)
        if (!Files.isRegularFile(dest)) {
            Files.createDirectories(dir)
            Files.write(dest, document.bytes)
        }
        "output/${id}/${filename}"
    }

}
