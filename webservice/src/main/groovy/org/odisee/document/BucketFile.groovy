/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import org.odisee.api.OdiseeException
import org.odisee.io.OdiseePath
import org.odisee.io.SafePaths

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * {@code $ODISEE_HOME/etc/buckets}. One line per user:
 * {@code username endpoint region bucket accessKey secret}.
 * The file is read on each store. A restart is not required.
 * {@code odictl bucket} is the only writer.
 * The secret is the rest of the line, so it may contain spaces.
 */
final class BucketFile {

    private BucketFile() {
    }

    static final class Record {
        final String user
        final String endpoint
        final String region
        final String bucket
        final String accessKey
        final String secret

        Record(String user, String endpoint, String region, String bucket, String accessKey, String secret) {
            this.user = user
            this.endpoint = endpoint
            this.region = region
            this.bucket = bucket
            this.accessKey = accessKey
            this.secret = secret
        }
    }

    static Path location() {
        OdiseePath.ODISEE_HOME.resolve('etc').resolve('buckets')
    }

    /**
     * Reads the file every time. There is no cached copy.
     */
    static List<Record> read(Path file) {
        if (file == null || !Files.exists(file)) {
            return []
        }
        List<Record> records = []
        Files.readAllLines(file, StandardCharsets.UTF_8).each { String line ->
            String trimmed = line.trim()
            if (!trimmed || trimmed.startsWith('#')) {
                return
            }
            records << parseLine(trimmed)
        }
        records
    }

    static Record find(String user) {
        String name = SafePaths.requireSimpleName(user, 'user')
        read(location()).find { it.user == name }
    }

    static Record require(String user) {
        Record record = find(user)
        if (record == null) {
            throw new OdiseeException("No bucket is configured for user '${user}'", OdiseeException.UNPROCESSABLE)
        }
        record
    }

    static Record parseLine(String line) {
        String[] parts = (line == null ? '' : line.trim()).split(/\s+/, 6)
        if (parts.length < 6) {
            throw new OdiseeException('Bucket configuration requires user, endpoint, region, bucket, accessKey, and secret', OdiseeException.BAD_REQUEST)
        }
        record(parts[0], parts[1], parts[2], parts[3], parts[4], parts[5])
    }

    static Record record(String user, String endpoint, String region, String bucket, String accessKey, String secret) {
        String name = SafePaths.requireSimpleName(user, 'user')
        String url = requireEndpoint(endpoint)
        String regionName = requireToken(region, 'region', /[a-z0-9-]+/)
        String bucketName = requireBucket(bucket)
        String keyId = requireToken(accessKey, 'accessKey', /[A-Za-z0-9._-]{1,128}/)
        String secretValue = secret == null ? '' : secret.trim()
        if (!secretValue || secretValue.contains('\n') || secretValue.contains('\r')) {
            throw new OdiseeException('A secret is required', OdiseeException.BAD_REQUEST)
        }
        new Record(name, url, regionName, bucketName, keyId, secretValue)
    }

    private static String requireEndpoint(String endpoint) {
        String value = endpoint == null ? '' : endpoint.trim()
        URI uri
        try {
            uri = new URI(value)
        } catch (URISyntaxException ignored) {
            throw new OdiseeException("Invalid endpoint '${endpoint}'", OdiseeException.BAD_REQUEST)
        }
        String scheme = uri.scheme?.toLowerCase()
        if ((scheme != 'http' && scheme != 'https') || !uri.host || uri.userInfo || uri.rawQuery || uri.fragment) {
            throw new OdiseeException("Invalid endpoint '${endpoint}'", OdiseeException.BAD_REQUEST)
        }
        value
    }

    private static String requireBucket(String bucket) {
        String value = requireToken(bucket, 'bucket', /[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]/)
        if (value.contains('..')) {
            throw new OdiseeException("Invalid bucket '${bucket}'", OdiseeException.BAD_REQUEST)
        }
        value
    }

    private static String requireToken(String value, String label, String pattern) {
        String token = value == null ? '' : value.trim()
        if (!(token ==~ pattern)) {
            throw new OdiseeException("Invalid ${label} '${value}'", OdiseeException.BAD_REQUEST)
        }
        token
    }

}
