/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import groovy.json.JsonException
import org.odisee.api.ErrorBody
import org.odisee.api.OdiseeException
import org.odisee.ooo.connection.OdiseeServerException
import org.odisee.ooo.connection.OdiseeServerRuntimeException
import org.xml.sax.SAXException

import java.util.zip.ZipException

/**
 * HTTP status and body for a failed request.
 * 400 is a bad request. 401 is no login. 404 is a missing template.
 * 422 is an instruction the schema allowed.
 * 500 is an unexpected server error. 503 is the office pool.
 * This is the only place that chooses the status. The body is {@link ErrorBody}.
 */
final class HttpStatuses {

    private HttpStatuses() {
    }

    static int statusFor(Throwable throwable) {
        Throwable current = throwable
        while (current != null) {
            if (current instanceof OdiseeServerException || current instanceof OdiseeServerRuntimeException) {
                return 503
            }
            if (current instanceof OdiseeException) {
                return ((OdiseeException) current).httpStatus ?: OdiseeException.BAD_REQUEST
            }
            if (current instanceof SAXException || current instanceof JsonException || current instanceof ZipException) {
                return OdiseeException.BAD_REQUEST
            }
            current = current.cause
        }
        return OdiseeException.SERVER_ERROR
    }

    static void apply(Object response, Throwable throwable) {
        int status = statusFor(throwable)
        response.reset()
        response.status = status
        response.contentType = ErrorBody.CONTENT_TYPE
        response.outputStream << ErrorBody.json(status, throwable?.message)
        response.outputStream.flush()
    }

}
