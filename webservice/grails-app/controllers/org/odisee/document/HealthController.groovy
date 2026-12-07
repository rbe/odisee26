/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import grails.util.Metadata

/**
 * {@code GET /health} of rule 2 of rbe/orgme-contract. It needs a login like every route except {@code /ready}.
 * It reads no data file and calls no office instance.
 */
class HealthController {

    def index() {
        response.status = 200
        response.contentType = 'application/json; charset=UTF-8'
        response.outputStream << SubsystemHealth.json(Metadata.current.getApplicationVersion())
        response.outputStream.flush()
        response.outputStream.close()
    }

}
