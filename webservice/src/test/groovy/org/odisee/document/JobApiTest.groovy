package org.odisee.document

// id: ADR-0006

import com.sun.net.httpserver.HttpServer
import groovy.json.JsonSlurper
import groovy.test.GroovyTestCase
import groovy.xml.DOMBuilder
import org.odisee.api.OdiseeException
import org.odisee.io.TenantPaths
import org.w3c.dom.Element

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileTime
import java.security.Principal
import java.util.concurrent.Executor

class JobApiTest extends GroovyTestCase {

    private List<String> users = []

    @Override
    protected void tearDown() {
        users.each { String name ->
            TenantPaths.userRoot(name).toFile().deleteDir()
        }
        Files.deleteIfExists(CallbackAllowList.location())
    }

    void testAnUpdateChangesOnlyItsOwnJobFile() {
        String ada = user('jobfiles')
        JobStore.create(ada, 'job-a', null)
        JobStore.create(ada, 'job-b', null)
        String before = Files.readString(JobStore.file(ada, 'job-b'))

        Map updated = JobStore.update(ada, 'job-a', [status: 'running'])

        assertEquals('running', updated.status)
        assertEquals('running', JobStore.require(ada, 'job-a').status)
        assertEquals(before, Files.readString(JobStore.file(ada, 'job-b')))
        try {
            JobStore.update(ada, 'job-none', [status: 'running'])
            fail('no such job')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.NOT_FOUND, e.httpStatus)
        }
        try {
            JobStore.file(ada, '../job-a')
            fail('a job id is a simple name')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.BAD_REQUEST, e.httpStatus)
        }
    }

    void testAJobOlderThanTheRetentionTimeIsDeletedWithItsOutput() {
        String ada = user('jobold')
        long day = 24L * 60L * 60L * 1000L
        long now = System.currentTimeMillis()
        ['old', 'young'].each { String id ->
            JobStore.create(ada, id, null)
            Path output = TenantPaths.outputDir(ada).resolve(id)
            Files.createDirectories(output)
            Files.writeString(output.resolve('Letter.pdf'), '%PDF')
        }
        Path other = TenantPaths.outputDir(ada).resolve('not-a-job')
        Files.createDirectories(other)
        Files.setLastModifiedTime(JobStore.file(ada, 'old'), FileTime.fromMillis(now - 8L * day))
        Files.setLastModifiedTime(JobStore.file(ada, 'young'), FileTime.fromMillis(now - 6L * day))

        assertEquals(7L, JobStore.retentionDays())
        assertEquals(['old'], JobStore.deleteExpired(ada, now))

        assertNull(JobStore.find(ada, 'old'))
        assertFalse(Files.exists(TenantPaths.outputDir(ada).resolve('old')))
        assertEquals('queued', JobStore.require(ada, 'young').status)
        assertTrue(Files.isRegularFile(TenantPaths.outputDir(ada).resolve('young').resolve('Letter.pdf')))
        assertTrue(Files.isDirectory(other))
    }

    void testTheRetentionSettingChangesTheDaysAndZeroKeepsEachJob() {
        String ada = user('jobkeep')
        long day = 24L * 60L * 60L * 1000L
        long now = System.currentTimeMillis()
        JobStore.create(ada, 'job-1', null)
        Files.setLastModifiedTime(JobStore.file(ada, 'job-1'), FileTime.fromMillis(now - 3L * day))
        try {
            System.setProperty(JobStore.RETENTION_DAYS_PROPERTY, '0')
            assertEquals([], JobStore.deleteExpired(ada, now + 400L * day))
            System.setProperty(JobStore.RETENTION_DAYS_PROPERTY, 'seven')
            assertEquals(7L, JobStore.retentionDays())
            System.setProperty(JobStore.RETENTION_DAYS_PROPERTY, '2')
            assertEquals(['job-1'], JobStore.deleteExpired(ada, now))
        } finally {
            System.clearProperty(JobStore.RETENTION_DAYS_PROPERTY)
        }
    }

    void testANewJobDeletesTheOldJobsOfItsUser() {
        String ada = user('jobsweep')
        JobStore.create(ada, 'old', null)
        Files.setLastModifiedTime(JobStore.file(ada, 'old'),
                FileTime.fromMillis(System.currentTimeMillis() - 8L * 24L * 60L * 60L * 1000L))
        JobService jobs = new JobService()
        jobs.odiseeService = new OdiseeService() {
            @Override
            List<Document> generateDocument(Principal principal, Element xml, boolean dryRun, String requestId) {
                []
            }
        }
        jobs.executor = { Runnable command -> command.run() } as Executor

        String id = jobs.submit(principal(ada), request(), null)

        assertNull(JobStore.find(ada, 'old'))
        assertEquals('failed', JobStore.require(ada, id).status)
    }

    void testCallbackBelongsOnTheJobNotTheSynchronousPost() {
        assertNull(DocumentController.callbackForGenerate('https://hooks.example/done'))
        assertEquals('https://hooks.example/done', DocumentController.callbackForJob('https://hooks.example/done'))
        assertNull(DocumentController.callbackForJob('  '))
    }

    void testAJobIsAPrivateJsonFile() {
        String ada = user('jobada')
        String bee = user('jobbee')
        Map created = JobStore.create(ada, 'job-1', 'https://hooks.example/done')
        assertEquals('queued', created.status)
        assertEquals('https://hooks.example/done', created.callback)

        Path file = JobStore.file(ada, 'job-1')
        assertEquals('job-1.json', file.fileName.toString())
        assertTrue(file.toString().contains("${File.separator}user${File.separator}${ada}${File.separator}jobs${File.separator}"))
        assertEquals('job-1', new JsonSlurper().parse(file.toFile()).id)

        Map reread = JobStore.find(ada, 'job-1')
        assertEquals('queued', reread.status)
        assertNull(JobStore.find(bee, 'job-1'))
        try {
            JobStore.require(bee, 'job-1')
            fail('bee can see ada')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.NOT_FOUND, e.httpStatus)
        }
    }

    void testSubmitReturnsAnIdAndGetReturnsStatusInstructionAndFile() {
        String ada = user('jobrun')
        JobService jobs = service(ada) { Document document ->
            document.filename = 'Letter.pdf'
            document.bytes = 'pdf-bytes'.getBytes('UTF-8')
            [document]
        }
        jobs.executor = inline()
        String id = jobs.submit(principal(ada), request(), null)

        Map job = JobStore.require(ada, id)
        assertEquals('succeeded', job.status)
        assertNull(job.failedInstruction)
        byte[] file = JobStore.fileBytes(ada, job)
        assertEquals('pdf-bytes', new String(file, 'UTF-8'))
        Map body = new JsonSlurper().parseText(JobResponses.statusBody(job, file))
        assertEquals('succeeded', body.status)
        assertNull(body.failedInstruction)
        assertEquals('pdf-bytes', new String(Base64.decoder.decode(body.file.toString()), 'UTF-8'))
        assertEquals(JobResponses.ACCEPTED, 202)
        assertTrue(JobResponses.accepted(id).contains(id))
    }

    void testFailedInstructionIsStoredOnTheJob() {
        String ada = user('jobfail')
        JobService jobs = service(ada) {
            throw new OdiseeException('Document instructions failed: cell Sheet1 B2: missing', OdiseeException.UNPROCESSABLE)
        }
        jobs.executor = inline()
        String id = jobs.submit(principal(ada), request(), null)

        Map job = JobStore.require(ada, id)
        assertEquals('failed', job.status)
        assertEquals('cell Sheet1 B2: missing', job.failedInstruction)
        assertNull(job.file)
        Map body = new JsonSlurper().parseText(JobResponses.statusBody(job, null))
        assertEquals('cell Sheet1 B2: missing', body.failedInstruction)
        assertNull(body.file)
    }

    void testQueuedJobIsOnDiskBeforeItRuns() {
        String ada = user('jobqueue')
        JobService jobs = service(ada) { Document document ->
            document.filename = 'Letter.pdf'
            document.bytes = 'later'.getBytes('UTF-8')
            [document]
        }
        jobs.executor = new Executor() {
            @Override
            void execute(Runnable command) {
            }
        }
        String id = jobs.submit(principal(ada), request(), 'https://hooks.example/done')

        Map job = JobStore.find(ada, id)
        assertEquals('queued', job.status)
        assertEquals('https://hooks.example/done', job.callback)
        assertTrue(Files.isRegularFile(JobStore.file(ada, id)))
    }

    void testOffListCallbackIsNotPosted() {
        String ada = user('joboff')
        boolean posted = false
        JobService jobs = service(ada) { Document document ->
            document.filename = 'Letter.pdf'
            document.bytes = 'pdf'.getBytes('UTF-8')
            [document]
        }
        jobs.executor = inline()
        jobs.poster = { URI uri, String body -> posted = true }
        allowCallbackHost('bee', '203.0.113.5')
        allowCallbackHost(ada, 'hooks.example')
        jobs.submit(principal(ada), request(), 'http://203.0.113.5/done')

        assertFalse(posted)
        assertFalse(CallbackAllowList.permits(ada, 'http://203.0.113.5/done'))
        assertTrue(CallbackAllowList.permits('bee', 'http://203.0.113.5/done'))
        assertTrue(CallbackAllowList.permits(ada, 'https://hooks.example/done'))
    }

    void testAllowListedCallbackIsPosted() {
        String ada = user('jobhook')
        HttpServer server = HttpServer.create(new InetSocketAddress('127.0.0.1', 0), 0)
        List<String> methods = []
        List<String> bodies = []
        server.createContext('/done') { exchange ->
            methods << exchange.requestMethod
            bodies << new String(exchange.requestBody.bytes, 'UTF-8')
            exchange.sendResponseHeaders(204, -1)
            exchange.close()
        }
        server.start()
        try {
            allowCallbackHost(ada, 'hooks.example')
            JobService jobs = service(ada) { Document document ->
                document.filename = 'Letter.pdf'
                document.bytes = 'pdf'.getBytes('UTF-8')
                [document]
            }
            jobs.executor = inline()
            jobs.callbackResolver = CallbackPoster.loopbackResolverForTest('hooks.example')
            String id = jobs.submit(principal(ada), request(), "http://hooks.example:${server.address.port}/done")

            assertEquals(['POST'], methods)
            assertTrue(bodies[0].contains('"status":"succeeded"'))
            assertTrue(bodies[0].contains("/odisee/document/jobs/${id}"))
        } finally {
            server.stop(0)
        }
    }

    void testAsyncJobPreservesOutputDirectoryAndSkipsDuplicateWrite() {
        String ada = user('jobnodup')
        byte[] payload = '%PDF-job-once'.getBytes('UTF-8')
        JobService jobs = new JobService()
        jobs.executor = inline()
        jobs.odiseeService = new OdiseeService() {
            @Override
            List<Document> generateDocument(Principal principal, Element xml, boolean dryRun, String requestId) {
                assertNotNull(requestId)
                Path dir = TenantPaths.outputDir(principal.name).resolve(requestId)
                Files.createDirectories(dir)
                Path saved = dir.resolve('Letter.pdf')
                Files.write(saved, payload)
                try {
                    Files.setPosixFilePermissions(
                            saved,
                            java.nio.file.attribute.PosixFilePermissions.fromString('r--------'))
                } catch (UnsupportedOperationException ignored) {
                }
                Document doc = new Document()
                doc.filename = 'Letter.pdf'
                doc.bytes = payload
                [doc]
            }
        }
        String id = jobs.submit(principal(ada), request(), null)

        Path saved = TenantPaths.outputDir(ada).resolve(id).resolve('Letter.pdf')
        try {
            Map job = JobStore.require(ada, id)
            assertEquals('succeeded', job.status)
            assertTrue(Files.isRegularFile(saved))
            assertEquals('%PDF-job-once', new String(JobStore.fileBytes(ada, job), 'UTF-8'))
        } finally {
            try {
                if (Files.exists(saved)) {
                    Files.setPosixFilePermissions(
                            saved,
                            java.nio.file.attribute.PosixFilePermissions.fromString('rw-------'))
                }
            } catch (UnsupportedOperationException ignored) {
            }
        }
    }

    // odictl callback-host writes this file in production.
    private static void allowCallbackHost(String user, String host) {
        Files.createDirectories(CallbackAllowList.location().parent)
        Files.writeString(CallbackAllowList.location(), "${user} ${host}\n".toString(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)
    }

    void testCallbackHostIsPerUser() {
        allowCallbackHost('ada', 'Hooks.Example')
        allowCallbackHost('bee', 'hooks.example')
        assertTrue(CallbackAllowList.hosts(CallbackAllowList.location(), 'ada').contains('hooks.example'))
        assertTrue(CallbackAllowList.permits('ada', 'https://HOOKS.example/done'))
        assertTrue(CallbackAllowList.permits('bee', 'https://hooks.example/done'))
        assertFalse(CallbackAllowList.permits('cara', 'https://hooks.example/done'))
        assertNull(CallbackAllowList.normalizeAllowedHost('https://hooks.example/done'))
        assertFalse(CallbackAllowList.permits('ada', 'file:///tmp/x'))
        assertFalse(CallbackAllowList.permits('ada', 'not a url'))
    }

    void testSynchronousGenerateDoesNotWriteAJobList() {
        String name = user('jobgen')
        OdiseeService service = new OdiseeService()
        service.templateService = new TemplateService()
        service.requestService = new RequestService()
        try {
            service.generateDocument(principal(name), request())
            fail('missing template')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.NOT_FOUND, e.httpStatus)
        }
        assertFalse(Files.exists(JobStore.directory(name)))
    }

    private String user(String name) {
        users << name
        name
    }

    private static Principal principal(String name) {
        [getName: { name }] as Principal
    }

    private static Element request() {
        DOMBuilder.parse(new StringReader('''<odisee>
  <request name="One">
    <template name="Letter" outputFormat="pdf"/>
    <instructions><userfield name="Hallo">x</userfield></instructions>
  </request>
</odisee>''')).documentElement
    }

    private static Executor inline() {
        new Executor() {
            @Override
            void execute(Runnable command) {
                command.run()
            }
        }
    }

    private static JobService service(String name, Closure generator) {
        JobService jobs = new JobService()
        jobs.odiseeService = new OdiseeService() {
            @Override
            List<Document> generateDocument(Principal principal, Element xml, boolean dryRun, String requestId) {
                assertEquals(name, principal.name)
                assertFalse(dryRun)
                assertNotNull(requestId)
                generator.call(new Document())
            }
        }
        jobs
    }

}
