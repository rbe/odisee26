/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.api

import groovy.json.JsonOutput

/**
 * The body of each answer with a status of 400 or more: {@code {"error": "<text>"}}
 * (rule 3 of rbe/orgme-contract). A 5xx answer carries a fixed text and never the internal message.
 */
final class ErrorBody {

    static final String CONTENT_TYPE = 'application/json; charset=UTF-8'

    static final String SERVER_ERROR_TEXT = 'Odisee could not answer the request because of an internal error.'

    static final String OFFICE_BUSY_TEXT = 'No office instance could take the request. Try again later.'

    static final String NO_LOGIN_TEXT = 'Authentication required'

    private ErrorBody() {
    }

    static String json(int status, String message) {
        JsonOutput.toJson([error: textFor(status, message)])
    }

    static String textFor(int status, String message) {
        if (status == 503) {
            return OFFICE_BUSY_TEXT
        }
        if (status >= 500) {
            return SERVER_ERROR_TEXT
        }
        message?.trim() ?: "The request failed with HTTP ${status}."
    }

}
