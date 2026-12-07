/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.odisee.api.OdiseeException
import org.odisee.io.SafePaths
import org.odisee.io.TenantPaths

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit

/**
 * A job is the file {@code var/user/{name}/jobs/{id}.json}. One file per job.
 * It is not process memory and not a shared table.
 * A job that is older than the retention time is deleted with its output directory.
 */
final class JobStore {

    static final String RETENTION_DAYS_PROPERTY = 'odisee.jobs.retention.days'

    static final long DEFAULT_RETENTION_DAYS = 7L

    private static final String SUFFIX = '.json'

    /** One JVM changes one job in one thread at a time. */
    private static final Object[] LOCKS = (0..<64).collect { new Object() } as Object[]

    private JobStore() {
    }

    static Path directory(String user) {
        TenantPaths.userRoot(user).resolve('jobs')
    }

    static Path file(String user, String id) {
        directory(user).resolve(SafePaths.requireSimpleName(id, 'job') + SUFFIX)
    }

    static Map create(String user, String id, String callback) {
        Map job = [
                id               : id,
                status           : 'queued',
                failedInstruction: null,
                file             : null,
                filename         : null,
                callback         : callback
        ]
        write(user, id, job)
        job
    }

    /**
     * @return the job with the new fields
     */
    static Map update(String user, String id, Map fields) {
        synchronized (lockOf(user, id)) {
            Map job = require(user, id)
            fields?.each { key, value -> job[key.toString()] = value }
            write(user, id, job)
            return job
        }
    }

    static Map find(String user, String id) {
        Path path = file(user, id)
        if (!Files.isRegularFile(path)) {
            return null
        }
        Object parsed = new JsonSlurper().parse(path.toFile())
        parsed instanceof Map ? copy(parsed) : null
    }

    static Map require(String user, String id) {
        Map job = find(user, id)
        if (job == null) {
            throw new OdiseeException("Job '${id}' does not exist", OdiseeException.NOT_FOUND)
        }
        job
    }

    static byte[] fileBytes(String user, Map job) {
        if (job == null || job.file == null) {
            return null
        }
        Path path = SafePaths.resolveInside(TenantPaths.userRoot(user), job.file.toString())
        if (!Files.isRegularFile(path)) {
            return null
        }
        Files.readAllBytes(path)
    }

    /**
     * The days that a job stays. 0 keeps each job until an admin deletes it.
     */
    static long retentionDays() {
        String raw = System.getProperty(RETENTION_DAYS_PROPERTY)
        if (raw == null || raw.isBlank()) {
            return DEFAULT_RETENTION_DAYS
        }
        try {
            long days = Long.parseLong(raw.trim())
            return days < 0L ? DEFAULT_RETENTION_DAYS : days
        } catch (NumberFormatException notANumber) {
            return DEFAULT_RETENTION_DAYS
        }
    }

    /**
     * Delete each job of the user whose file was last written more than the retention time before {@code now},
     * and the output directory of that job.
     * @return the ids of the deleted jobs
     */
    static List<String> deleteExpired(String user, long nowMillis) {
        long days = retentionDays()
        Path jobs = directory(user)
        if (days == 0L || !Files.isDirectory(jobs)) {
            return []
        }
        long limit = nowMillis - TimeUnit.DAYS.toMillis(days)
        List<String> deleted = []
        Files.newDirectoryStream(jobs, '*' + SUFFIX).withCloseable { stream ->
            stream.each { Path path ->
                if (Files.getLastModifiedTime(path).toMillis() < limit) {
                    String name = path.fileName.toString()
                    String id = name.substring(0, name.length() - SUFFIX.length())
                    deleteOutput(user, id)
                    Files.deleteIfExists(path)
                    deleted << id
                }
            }
        }
        deleted
    }

    /**
     * Only a directory directly under the output directory of the user is deleted.
     */
    private static void deleteOutput(String user, String id) {
        Path root = TenantPaths.outputDir(user).toAbsolutePath().normalize()
        Path output = root.resolve(id).normalize()
        if (output.parent == root && Files.isDirectory(output)) {
            output.toFile().deleteDir()
        }
    }

    private static Object lockOf(String user, String id) {
        LOCKS[Math.floorMod(Objects.hash(user, id), LOCKS.length)]
    }

    private static void write(String user, String id, Map job) {
        Path path = file(user, id)
        Files.createDirectories(path.parent)
        String json = JsonOutput.prettyPrint(JsonOutput.toJson(job))
        Path tmp = path.resolveSibling(path.fileName.toString() + '.tmp')
        Files.writeString(tmp, json + System.lineSeparator(), StandardCharsets.UTF_8)
        Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private static Map copy(Object item) {
        Map copy = new LinkedHashMap()
        if (item instanceof Map) {
            ((Map) item).each { key, value -> copy[key.toString()] = value }
        }
        copy
    }

}
