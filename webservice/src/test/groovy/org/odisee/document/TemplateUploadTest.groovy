package org.odisee.document

// id: ADR-0004

import groovy.test.GroovyTestCase
import org.odisee.api.OdiseeException
import org.odisee.io.TenantPaths

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TemplateUploadTest extends GroovyTestCase {

    private static final String WRITER_TEMPLATE = 'application/vnd.oasis.opendocument.text-template'

    private List<String> users = []

    @Override
    protected void tearDown() {
        users.each { String name ->
            TenantPaths.userRoot(name).toFile().deleteDir()
        }
    }

    void testAnUploadOfANewNameIsRevisionOne() {
        String ada = user('uploadada')

        Path stored = TemplateUpload.store(ada, 'Invoice', template(WRITER_TEMPLATE))

        assertEquals(TenantPaths.templateDir(ada).resolve('Invoice').resolve('rev').resolve('1.ott'), stored)
        Map catalog = TemplateCatalog.describe(ada, 'Invoice')
        assertEquals('1', catalog.revision)
        assertEquals(['Total'], catalog.userFields)
    }

    void testAnUploadOfAnExistingNameAddsTheNextRevisionAndKeepsTheOldFile() {
        String bee = user('uploadbee')
        Path dir = TenantPaths.templateDir(bee)
        Files.createDirectories(dir)
        byte[] first = template(WRITER_TEMPLATE)
        Files.write(dir.resolve('Invoice.ott'), first)

        Path second = TemplateUpload.store(bee, 'Invoice', template(WRITER_TEMPLATE))
        Path third = TemplateUpload.store(bee, 'Invoice', template(WRITER_TEMPLATE))

        assertEquals('2.ott', second.fileName.toString())
        assertEquals('3.ott', third.fileName.toString())
        assertEquals(first.toList(), Files.readAllBytes(dir.resolve('Invoice.ott')).toList())
        assertEquals(['1', '2', '3'], TemplateLocator.revisions(dir, 'Invoice'))
        assertEquals(third, TemplateLocator.locate(dir, 'Invoice', null))
        assertEquals([], Files.list(second.parent).findAll { it.fileName.toString().endsWith('.tmp') }.toList())
    }

    void testTheMimetypeOfTheFileChoosesTheExtension() {
        assertEquals('ots', TemplateUpload.extensionOf(template('application/vnd.oasis.opendocument.spreadsheet-template')))
        assertEquals('otp', TemplateUpload.extensionOf(template('application/vnd.oasis.opendocument.presentation-template')))
    }

    void testADocumentThatIsNotATemplateIsUnprocessable() {
        String cara = user('uploadcara')
        [template('application/vnd.oasis.opendocument.text'), 'not a zip'.getBytes('UTF-8'), mimetypeOnly(WRITER_TEMPLATE)].each { byte[] bytes ->
            try {
                TemplateUpload.store(cara, 'Invoice', bytes)
                fail('not a template')
            } catch (OdiseeException e) {
                assertEquals(OdiseeException.UNPROCESSABLE, e.httpStatus)
            }
        }
        Path revDir = TenantPaths.templateDir(cara).resolve('Invoice').resolve('rev')
        assertTrue(!Files.exists(revDir) || Files.list(revDir).count() == 0)
    }

    void testATemplateNameWithASeparatorIsABadRequest() {
        try {
            TemplateUpload.store(user('uploaddan'), '../Invoice', template(WRITER_TEMPLATE))
            fail('a template name is a simple name')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.BAD_REQUEST, e.httpStatus)
        }
    }

    void testABodyOverTheLimitIsTooLargeAndAnEmptyBodyIsABadRequest() {
        try {
            TemplateUpload.readBody(new ByteArrayInputStream(new byte[TemplateUpload.MAX_BYTES + 1]))
            fail('too large')
        } catch (OdiseeException e) {
            assertEquals(TemplateUpload.PAYLOAD_TOO_LARGE, e.httpStatus)
            assertEquals(413, HttpStatuses.statusFor(e))
        }
        try {
            TemplateUpload.readBody(new ByteArrayInputStream(new byte[0]))
            fail('empty')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.BAD_REQUEST, e.httpStatus)
        }
        assertEquals(TemplateUpload.MAX_BYTES, TemplateUpload.readBody(new ByteArrayInputStream(new byte[TemplateUpload.MAX_BYTES])).length)
    }

    void testOdictlTemplatesCopiesNewFilesAndSkipsExistingFiles() {
        Path home = Files.createTempDirectory('odictl-templates')
        Path source = Files.createTempDirectory('odictl-source')
        try {
            Files.write(source.resolve('Invoice.ott'), template(WRITER_TEMPLATE))
            Files.write(source.resolve('Offer.ots'), template('application/vnd.oasis.opendocument.spreadsheet-template'))
            Files.writeString(source.resolve('notes.txt'), 'no template')
            Path target = home.resolve('var/user/orgme/template')
            Files.createDirectories(target)
            Files.writeString(target.resolve('Offer.ots'), 'kept')

            Map result = odictl(home, 'templates', 'orgme', source.toString())

            assertEquals(0, result.exit)
            assertTrue(result.out.contains('copied Invoice.ott'))
            assertTrue(result.out.contains('skipped Offer.ots, it exists'))
            assertTrue(result.out.contains('1 copied, 1 skipped'))
            assertTrue(Files.isRegularFile(target.resolve('Invoice.ott')))
            assertEquals('kept', Files.readString(target.resolve('Offer.ots')))
            assertFalse(Files.exists(target.resolve('notes.txt')))
            assertEquals(1, odictl(home, 'templates', '../orgme', source.toString()).exit)
        } finally {
            home.toFile().deleteDir()
            source.toFile().deleteDir()
        }
    }

    private String user(String name) {
        users << name
        name
    }

    private static Map odictl(Path home, String... args) {
        Path script = Paths.get('src/main/container/bin/odictl').toAbsolutePath()
        ProcessBuilder builder = new ProcessBuilder(['bash', script.toString()] + args.toList())
        builder.environment().put('ODISEE_HOME', home.toString())
        builder.redirectErrorStream(true)
        Process process = builder.start()
        String out = process.inputStream.text
        assertTrue(process.waitFor(30, TimeUnit.SECONDS))
        [exit: process.exitValue(), out: out]
    }

    private static byte[] mimetypeOnly(String mimetype) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream()
        new ZipOutputStream(bytes).withCloseable { ZipOutputStream zip ->
            zip.putNextEntry(new ZipEntry('mimetype'))
            zip.write(mimetype.getBytes('US-ASCII'))
            zip.closeEntry()
        }
        bytes.toByteArray()
    }

    private static byte[] template(String mimetype) {
        String content = '''<?xml version="1.0" encoding="UTF-8"?>
<office:document-content xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0">
 <office:body><office:text>
  <text:user-field-decls><text:user-field-decl text:name="Total" office:value-type="string"/></text:user-field-decls>
 </office:text></office:body>
</office:document-content>
'''
        byte[] mime = mimetype.getBytes('US-ASCII')
        CRC32 crc = new CRC32()
        crc.update(mime)
        ByteArrayOutputStream bytes = new ByteArrayOutputStream()
        new ZipOutputStream(bytes).withCloseable { ZipOutputStream zip ->
            ZipEntry stored = new ZipEntry('mimetype')
            stored.method = ZipEntry.STORED
            stored.size = mime.length
            stored.crc = crc.value
            zip.putNextEntry(stored)
            zip.write(mime)
            zip.closeEntry()
            zip.putNextEntry(new ZipEntry('content.xml'))
            zip.write(content.getBytes('UTF-8'))
            zip.closeEntry()
        }
        bytes.toByteArray()
    }

}
