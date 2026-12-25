package org.odisee.document

// id: ADR-0004

import groovy.test.GroovyTestCase

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** make demo-data: the invoice templates that OrgMe fills. */
class DemoDataTest extends GroovyTestCase {

    private static final List<String> TEMPLATES = ['demo-rechnung', 'demo-kleinunternehmer']

    /** The names that OrgMe sends (ADR-2026-12-19-pr2 of rbe/finanzdesk, decision 3). */
    private static final List<String> SHOWN_FIELDS = [
            'invoiceNumber', 'issueDate', 'deliveryPeriodStart', 'deliveryPeriodEnd', 'dueDate', 'currency',
            'seller.name', 'seller.iban', 'seller.taxId', 'buyer.name', 'buyer.city', 'totals.gross'
    ]

    private Path demo

    void setUp() {
        super.setUp()
        demo = Files.createTempDirectory('demo-data')
    }

    void tearDown() {
        demo.toFile().deleteDir()
        super.tearDown()
    }

    void testEachTemplateHasTheFieldsAndTheTableOfAnInvoice() {
        assertEquals(0, writeDemoData())
        TEMPLATES.each { String name ->
            Path template = TemplateLocator.locate(templateDir(), name, 'LATEST')
            Map inventory = TemplateCatalog.readInventory(template)
            assertEquals([], SHOWN_FIELDS - inventory.userFields)
            assertEquals(['lines'], inventory.tables)
            assertEquals('1', TemplateLocator.revisionOf(template))
        }
    }

    void testEachTemplateToImportPassesTheUploadCheck() {
        assertEquals(0, writeDemoData())
        TEMPLATES.each { String name ->
            byte[] bytes = Files.readAllBytes(demo.resolve("to-import/odisee26/${name}.ott"))
            assertEquals('ott', TemplateUpload.extensionOf(bytes))
        }
    }

    void testAnotherRunRemovesOnlyTheChangesInItsOwnFolders() {
        assertEquals(0, writeDemoData())
        Path upload = templateDir().resolve('demo-rechnung/rev/2.ott')
        Files.write(upload, [1] as byte[])
        Path core = demo.resolve('orgme/settings.json')
        Files.write(core, [2] as byte[])

        assertEquals(0, writeDemoData())

        assertFalse(Files.exists(upload))
        assertTrue(Files.exists(core))
    }

    void testAFolderWithFilesAndNoMarkerStaysUnchanged() {
        Files.write(demo.resolve('own.txt'), [3] as byte[])

        assertEquals(1, writeDemoData())

        assertEquals(['own.txt'], demo.toFile().list().toList())
    }

    private Path templateDir() {
        demo.resolve('orgme/odisee26/user/orgme/template')
    }

    private int writeDemoData() {
        Process script = new ProcessBuilder('sh', scriptFile().toString(), demo.toString())
                .redirectErrorStream(true).start()
        script.inputStream.text
        script.waitFor()
    }

    private static Path scriptFile() {
        List<Path> places = [Paths.get('src/test/demo/demo-data.sh'), Paths.get('webservice/src/test/demo/demo-data.sh')]
        places.find { Files.exists(it) }.toAbsolutePath()
    }
}
