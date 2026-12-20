package org.odisee.document

// id: ADR-0006

import groovy.json.JsonSlurper
import groovy.test.GroovyTestCase
import org.odisee.io.OdiseePath
import org.odisee.io.TenantPaths
import org.odisee.security.SubsystemListener

import java.nio.file.Files
import java.nio.file.Path

/**
 * The shapes of rbe/orgme-contract that Odisee answers: health, job state, and the start under OrgMe.
 */
class SubsystemContractTest extends GroovyTestCase {

    void testHealthNamesOdiseeItsVersionAndContractFour() {
        Map body = new JsonSlurper().parseText(SubsystemHealth.json('2.6.0')) as Map
        assertEquals([name: 'odisee26', version: '2.6.0', contract: 4], body)
        assertEquals('unknown', (new JsonSlurper().parseText(SubsystemHealth.json(null)) as Map).version)
    }

    void testASucceededJobIsDoneWithItsFileAsResult() {
        Map body = state([id: 'j1', status: 'succeeded', filename: 'Invoice.pdf', file: 'j1/Invoice.pdf', bucket: null, key: null])
        assertEquals('j1', body.id)
        assertEquals('done', body.state)
        assertNull(body.progress)
        assertEquals([filename: 'Invoice.pdf', document: '/document/jobs/j1', bucket: null, key: null], body.result)
        assertNull(body.error)
        assertEquals(['id', 'state', 'progress', 'result', 'error'] as Set, body.keySet())
    }

    void testAFailedJobNamesTheFailedInstruction() {
        Map body = state([id: 'j2', status: 'failed', failedInstruction: 'Userfield Total'])
        assertEquals('failed', body.state)
        assertNull(body.result)
        assertEquals('Instruction failed: Userfield Total', body.error)
        assertEquals('The document could not be made.', state([id: 'j3', status: 'failed']).error)
    }

    void testQueuedAndRunningKeepTheirNames() {
        ['queued', 'running'].each { String status ->
            Map body = state([id: 'j4', status: status])
            assertEquals(status, body.state)
            assertNull(body.result)
            assertNull(body.error)
        }
    }

    void testTheDataFolderOfOrgmeHoldsEveryDataFile() {
        Map before = [var: OdiseePath.ODISEE_VAR, user: OdiseePath.ODISEE_USER, tmp: OdiseePath.ODISEE_TMP, deploy: OdiseePath.ODISEE_DEPLOY]
        Path dir = Files.createTempDirectory('orgme-odisee26')
        try {
            assertNull(OdiseePath.subsystemDir(null, ' '))
            assertEquals(dir, OdiseePath.subsystemDir(dir.toString(), '/elsewhere'))
            OdiseePath.useSubsystemDir(dir)
            assertEquals(dir, OdiseePath.ODISEE_VAR)
            assertEquals(dir.resolve('tmp'), OdiseePath.ODISEE_TMP)
            assertEquals(dir.resolve('deploy'), OdiseePath.ODISEE_DEPLOY)
            assertTrue(Files.isDirectory(dir.resolve('tmp')))
            assertEquals(dir.resolve('user').resolve('orgme').resolve('template'), TenantPaths.templateDir('orgme'))
        } finally {
            OdiseePath.ODISEE_VAR = before.var
            OdiseePath.ODISEE_USER = before.user
            OdiseePath.ODISEE_TMP = before.tmp
            OdiseePath.ODISEE_DEPLOY = before.deploy
            dir.toFile().deleteDir()
        }
    }

    void testUnderOrgmeOdiseeListensWithHttpsOnLoopbackPort8080WithTheCertificateOfItsDataFolder() {
        List<String> keys = ['server.address', 'server.port', 'server.ssl.enabled',
                             'server.ssl.certificate', 'server.ssl.certificate-private-key']
        Map<String, String> before = keys.collectEntries { [(it): System.getProperty(it)] }
        try {
            assertFalse(SubsystemListener.apply(null))
            assertFalse(SubsystemListener.apply(''))
            assertTrue(SubsystemListener.apply('/data/odisee26'))
            assertEquals('127.0.0.1', System.getProperty('server.address'))
            assertEquals('8080', System.getProperty('server.port'))
            assertEquals('true', System.getProperty('server.ssl.enabled'))
            assertEquals('file:/data/odisee26/tls/cert.pem', System.getProperty('server.ssl.certificate'))
            assertEquals('file:/data/odisee26/tls/key.pem', System.getProperty('server.ssl.certificate-private-key'))
        } finally {
            before.each { String key, String value ->
                value == null ? System.clearProperty(key) : System.setProperty(key, value)
            }
        }
    }

    private static Map state(Map job) {
        new JsonSlurper().parseText(JobResponses.contractBody(job)) as Map
    }

}
