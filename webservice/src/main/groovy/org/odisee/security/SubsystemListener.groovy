/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.security

/**
 * Under OrgMe (rule 12 of rbe/orgme-contract, version 3), Odisee listens with HTTPS on 127.0.0.1 at its
 * fixed port 8080. The certificate is {@code tls/cert.pem} and its key {@code tls/key.pem} in the data
 * folder; entrypoint.sh of the image writes them. Spring Boot reads a system property before an
 * environment variable, so these values win over {@code SERVER_PORT}, {@code SERVER_ADDRESS}, and a
 * TLS setting of the image.
 */
final class SubsystemListener {

    static final String VARIABLE = 'ORGME_SUBSYSTEM_DIR'

    static final String ADDRESS = '127.0.0.1'

    static final String PORT = '8080'

    static final String CERT_FILE = 'tls/cert.pem'

    static final String KEY_FILE = 'tls/key.pem'

    private SubsystemListener() {
    }

    /**
     * Sets the listener when the data folder of OrgMe is set. Returns whether it did.
     */
    static boolean apply(String subsystemDir) {
        if (!subsystemDir?.trim()) {
            return false
        }
        String dir = subsystemDir.trim().replaceAll('/+$', '')
        System.setProperty('server.address', ADDRESS)
        System.setProperty('server.port', PORT)
        System.setProperty('server.ssl.enabled', 'true')
        System.setProperty('server.ssl.certificate', "file:${dir}/${CERT_FILE}".toString())
        System.setProperty('server.ssl.certificate-private-key', "file:${dir}/${KEY_FILE}".toString())
        true
    }

}
