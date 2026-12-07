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

/**
 * The body of {@code GET /health}: the subsystem name of rule 8, the program version, and the contract version.
 */
final class SubsystemHealth {

    static final String NAME = 'odisee26'

    static final int CONTRACT = 2

    private SubsystemHealth() {
    }

    static String json(String version) {
        JsonOutput.toJson([name: NAME, version: version?.trim() ?: 'unknown', contract: CONTRACT])
    }

}
