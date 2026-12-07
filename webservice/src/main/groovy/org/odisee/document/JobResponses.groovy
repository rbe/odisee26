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
 * JSON for the job routes. {@code POST /document/jobs} is 202 and a job id.
 * {@code GET /document/jobs/{id}} is the status, the failed instruction, and the file.
 * {@code GET /jobs/{id}} is the job state of the OrgMe contract.
 */
final class JobResponses {

    static final int ACCEPTED = 202

    private JobResponses() {
    }

    static String accepted(String id) {
        JsonOutput.toJson([id: id])
    }

    static String statusBody(Map job, byte[] file) {
        JsonOutput.toJson([
                id               : job?.id,
                status           : job?.status,
                failedInstruction: job?.failedInstruction,
                filename         : job?.filename,
                file             : file == null ? null : Base64.encoder.encodeToString(file),
                bucket           : job?.bucket,
                key              : job?.key
        ])
    }

    /**
     * The job state of rule 4 of rbe/orgme-contract, for {@code GET /jobs/{id}}.
     * {@code succeeded} is {@code done}. Odisee cannot measure progress. The result names the file, not its bytes.
     */
    static String contractBody(Map job) {
        String state = job?.status == 'succeeded' ? 'done' : job?.status
        JsonOutput.toJson([
                id      : job?.id,
                state   : state,
                progress: null,
                result  : state == 'done' ? [
                        filename: job?.filename,
                        document: "/document/jobs/${job?.id}".toString(),
                        bucket  : job?.bucket,
                        key     : job?.key
                ] : null,
                error   : state == 'failed' ? failureText(job) : null
        ])
    }

    static String failureText(Map job) {
        job?.failedInstruction ? "Instruction failed: ${job.failedInstruction}".toString() : 'The document could not be made.'
    }

    static String callbackBody(Map job) {
        JsonOutput.toJson([
                id               : job?.id,
                status           : job?.status,
                failedInstruction: job?.failedInstruction,
                file             : job?.id ? "/odisee/document/jobs/${job.id}" : null
        ])
    }

    static String failedInstruction(Throwable error) {
        if (!(error instanceof org.odisee.api.OdiseeException)) {
            return null
        }
        org.odisee.api.OdiseeException odisee = (org.odisee.api.OdiseeException) error
        if (odisee.httpStatus != org.odisee.api.OdiseeException.UNPROCESSABLE) {
            return null
        }
        String message = odisee.message ?: ''
        String prefix = 'Document instructions failed: '
        message.startsWith(prefix) ? message.substring(prefix.length()) : message
    }

}
