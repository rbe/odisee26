package org.odisee.document

// id: ADR-0001
// id: ADR-0002

import com.sun.star.beans.PropertyValue
import com.sun.star.beans.XPropertySet
import com.sun.star.lang.XComponent
import com.sun.star.lang.XServiceInfo
import com.sun.star.text.XTextCursor
import com.sun.star.text.XTextGraphicObjectsSupplier
import com.sun.star.text.XTextTable
import com.sun.star.text.XTextTablesSupplier
import com.sun.star.uno.UnoRuntime
import groovy.test.GroovyTestCase
import groovy.xml.DOMBuilder
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.odisee.api.OdiseeException
import org.odisee.io.OdiseePath
import org.odisee.io.TenantPaths
import org.odisee.ooo.connection.OfficeConnection
import org.odisee.ooo.connection.OfficeConnectionFactory
import org.odisee.shared.OdiseeConstant
import org.odisee.uno.UnoCategory
import org.odisee.writer.OOoBookmarkCategory
import org.odisee.writer.OOoCursorCategory
import org.odisee.writer.OOoDocumentCategory
import org.odisee.writer.OOoTextTableCategory
import org.w3c.dom.Element

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream

/**
 * One request for each instruction and post-process action that {@link GenerationBasisTest} does not send,
 * against LibreOffice listening on 127.0.0.1:2002. The templates and files are the delivered ones of
 * {@code src/main/container/var}. {@code ./gradlew libreOfficeTest} runs this class.
 */
class InstructionPathsTest extends GroovyTestCase {

    @SuppressWarnings('IntegerGetInteger') // The port is a system property on purpose.
    private static final int PORT = Integer.getInteger('odisee.libreoffice.port', 2002)

    private static final String USER = 'odisee'

    private OdiseeService service

    private RequestService requests

    private java.security.Principal caller = [getName: { USER }] as java.security.Principal

    private Path templates

    @Override
    protected void setUp() {
        Socket socket = new Socket()
        try {
            socket.connect(new InetSocketAddress('127.0.0.1', PORT), 2000)
        } catch (IOException e) {
            fail("LibreOffice is not accepting connections on 127.0.0.1:${PORT}. Run ./gradlew libreOfficeTest")
        } finally {
            socket.close()
        }
        Path home = OdiseePath.ODISEE_HOME
        Files.createDirectories(home.resolve('etc'))
        Files.write(home.resolve('etc/odiinst'),
                "odi1|127.0.0.1|${PORT}|/usr/lib/libreoffice||nologo|true\n".getBytes('UTF-8'))
        templates = OdiseePath.ODISEE_VAR.resolve('user').resolve(USER).resolve('template')
        Files.createDirectories(templates)
        ['HalloOdisee.ott', 'HelloOdisee.ott', 'ImageTest.ott'].each { String name ->
            Files.copy(containerVar().resolve('template').resolve(name), templates.resolve(name),
                    StandardCopyOption.REPLACE_EXISTING)
        }

        requests = new RequestService()
        requests.afterPropertiesSet()
        service = new OdiseeService()
        service.templateService = new TemplateService()
        service.requestService = requests
        service.storageService = new StorageService()
        PostProcessService post = new PostProcessService()
        post.storageService = service.storageService
        post.pdfService = new PdfService()
        service.postProcessService = post
    }

    void testTexttableInstructionWritesTheCell() {
        List documents = generate('HalloOdisee', 'pdf',
                '<texttable name="Tabelle1" coordinate="A4">cell-by-texttable</texttable>')

        assertEquals(1, documents.size())
        assertTrue(pdfText(documents[0].bytes).contains('cell-by-texttable'))
    }

    void testBookmarkInstructionWritesTheText() {
        List documents = generate('HelloOdisee', 'pdf', '<bookmark name="OdiseeLogo">text-at-bookmark</bookmark>')

        assertEquals(1, documents.size())
        assertTrue(pdfText(documents[0].bytes).contains('text-at-bookmark'))
    }

    void testImageInstructionWithBase64AddsOneImage() {
        String png = Base64.encoder.encodeToString(Files.readAllBytes(containerVar().resolve('image/Odisee_Logo.png')))
        int before = imageCount(Files.readAllBytes(templates.resolve('ImageTest.ott')))

        List documents = generate('ImageTest', 'odt',
                "<image type=\"image/png\" bookmark=\"ImageBookmark\" height=\"1000\">${png}</image>")

        assertEquals(1, documents.size())
        assertEquals(before + 1, imageCount(documents[0].bytes))
    }

    void testImageInstructionWithAFileUrlIs422() {
        try {
            generate('ImageTest', 'odt',
                    '<image type="image/png" url="file://image/Odisee_Logo.png" bookmark="ImageBookmark" height="1000"/>')
            fail('a file URL is not accepted')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.UNPROCESSABLE, e.httpStatus)
        }
    }

    void testMacroInstructionRunsAnApplicationMacro() {
        List documents = generate('HalloOdisee', 'pdf', '''<macro name="Tools.Strings.DeleteStr" language="Basic" location="application">
        <parameter>abc</parameter><parameter>b</parameter>
      </macro>''')

        assertEquals(1, documents.size())
    }

    void testMacroInstructionRunsAMacroOfTheOdiseeBasicLibrary() {
        List documents = generate('HalloOdisee', 'pdf', '''<macro name="Odisee.Basic.changeChar" language="Basic" location="application">
        <parameter>abc</parameter><parameter>b</parameter><parameter>x</parameter>
      </macro>''')

        assertEquals(1, documents.size())
    }

    void testMacroInstructionWithAnUnknownMacroIs422() {
        try {
            generate('HalloOdisee', 'pdf', '<macro name="Standard.NoModule.noMacro" language="Basic" location="document"/>')
            fail('the macro does not exist')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.UNPROCESSABLE, e.httpStatus)
        }
    }

    void testAutotextInstructionWithAnUnknownGroupIs422() {
        try {
            generate('HelloOdisee', 'pdf', '<autotext group="NoSuchGroup" name="NoSuchText" bookmark="OdiseeLogo"/>')
            fail('the autotext group does not exist')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.UNPROCESSABLE, e.httpStatus)
        }
    }

    void testMergeWithAppendsTheInputPdf() {
        Path merge = TenantPaths.workDir(USER).resolve('merge')
        Files.createDirectories(merge)
        Path appendix = containerVar().resolve('merge/AGB.pdf')
        Files.copy(appendix, merge.resolve('AGB.pdf'), StandardCopyOption.REPLACE_EXISTING)
        String xml = '''<odisee>
  <request name="MergeWith">
    <template name="HalloOdisee" outputFormat="pdf"/>
    <instructions><userfield name="Hallo">merge-with-value</userfield></instructions>
    <post-process>
      <action type="merge-with"><result-placeholder/><input filename="merge/AGB.pdf"/></action>
    </post-process>
  </request>
</odisee>'''

        List documents = service.generateDocument(caller, parse(xml))

        assertEquals(2, documents.size())
        def merged = documents.find { it.filename.endsWith('_merged.pdf') }
        def generated = documents.find { !it.filename.endsWith('_merged.pdf') }
        assertNotNull(merged)
        assertNotNull(generated)
        assertSame('the merged PDF is the last document', merged, documents.last())
        assertTrue(pdfText(merged.bytes).contains('merge-with-value'))
        assertEquals(pageCount(generated.bytes) + pageCount(Files.readAllBytes(appendix)), pageCount(merged.bytes))
    }

    void testGetTextCursorAndGetInfoReadAnOpenDocument() {
        withOpenTemplate('HalloOdisee.ott') { XComponent component ->
            XTextCursor cursor = OOoCursorCategory.getTextCursor(component)
            assertNotNull(cursor)

            Map info = use(UnoCategory) {
                def tables = component.uno(XTextTablesSupplier).textTables
                XTextTable table = (XTextTable) tables.getByName('Tabelle1').uno(XTextTable)
                OOoTextTableCategory.getInfo(table)
            } as Map
            assertEquals('Tabelle1', info.name)
            assertTrue((info.cellNames as List).contains('A4'))
        }
    }

    void testInsertGraphicAtBookmarkAddsOneGraphic() {
        Path logo = templates.resolve('Odisee_Logo.png')
        Files.copy(containerVar().resolve('image/Odisee_Logo.png'), logo, StandardCopyOption.REPLACE_EXISTING)
        withOpenTemplate('HelloOdisee.ott') { XComponent component ->
            List before = graphicNames(component)

            OOoBookmarkCategory.insertGraphicAtBookmark(component, 'OdiseeLogo', logo.toFile())

            List after = graphicNames(component)
            assertEquals("graphics before ${before}, after ${after}".toString(), before.size() + 1, after.size())
            assertTrue('the new graphic has a width', graphicWidth(component, (after - before)[0] as String) > 0)
        }
    }

    void testBasicInsertGraphicAtBookmarkAddsOneGraphicToAHiddenDocument() {
        assertBasicFunctionAddsOneGraphic('insertGraphicAtBookmark') { XComponent component, String url ->
            [component, 'OdiseeLogo', url] as Object[]
        }
    }

    void testBasicInsertGraphicAtEndAddsOneGraphicToAHiddenDocument() {
        assertBasicFunctionAddsOneGraphic('insertGraphicAtEnd') { XComponent component, String url ->
            [component, url] as Object[]
        }
    }

    /** Calls a function of the Odisee Basic module WriterGraphic with the hidden document as its first parameter. */
    private void assertBasicFunctionAddsOneGraphic(String function, Closure parameters) {
        Path logo = templates.resolve('Odisee_Logo.png')
        Files.copy(containerVar().resolve('image/Odisee_Logo.png'), logo, StandardCopyOption.REPLACE_EXISTING)
        withOpenTemplate('HelloOdisee.ott') { XComponent component ->
            List before = graphicNames(component)

            Object answer = OOoDocumentCategory.executeMacro(component,
                    "Odisee.WriterGraphic.${function}?language=Basic&location=application".toString(),
                    parameters(component, logo.toUri().toString()) as Object[])

            List after = graphicNames(component)
            assertEquals("the function answered ${answer}, graphics before ${before}, after ${after}".toString(),
                    before.size() + 1, after.size())
            assertTrue('the new graphic has a width', graphicWidth(component, (after - before)[0] as String) > 0)
        }
    }

    void testBasicOpenWriterAnswersAHiddenTextDocument() {
        assertBasicFunctionOpensADocument('openWriter_New', 'com.sun.star.text.TextDocument')
    }

    void testBasicOpenCalcAnswersAHiddenSpreadsheet() {
        assertBasicFunctionOpensADocument('openCalc', 'com.sun.star.sheet.SpreadsheetDocument',
                'private:factory/scalc')
    }

    /** Calls an open function of the Odisee Basic module Document with a media descriptor that hides the document. */
    private void assertBasicFunctionOpensADocument(String function, String service, String... path) {
        PropertyValue hidden = new PropertyValue()
        hidden.Name = 'Hidden'
        hidden.Value = Boolean.TRUE
        PropertyValue[] mediaDescriptor = [hidden] as PropertyValue[]
        List parameters = (path as List) + [mediaDescriptor]
        withOpenTemplate('HelloOdisee.ott') { XComponent component ->
            Object answer = OOoDocumentCategory.executeMacro(component,
                    "Odisee.Document.${function}?language=Basic&location=application".toString(),
                    parameters as Object[])

            XComponent opened = UnoRuntime.queryInterface(XComponent, answer)
            assertNotNull("the function answered ${answer}".toString(), opened)
            try {
                assertTrue(UnoRuntime.queryInterface(XServiceInfo, opened).supportsService(service))
            } finally {
                OOoDocumentCategory.close(opened)
            }
        }
    }

    private static int graphicWidth(XComponent component, String name) {
        use(UnoCategory) {
            def graphic = component.uno(XTextGraphicObjectsSupplier).graphicObjects.getByName(name)
            graphic.uno(XPropertySet).getPropertyValue('Width')
        } as int
    }

    private static List graphicNames(XComponent component) {
        use(UnoCategory) {
            component.uno(XTextGraphicObjectsSupplier).graphicObjects.elementNames as List
        } as List
    }

    private void withOpenTemplate(String name, Closure body) {
        OfficeConnectionFactory factory = requests.officeConnectionFactory
        OfficeConnection connection = factory.fetchConnection(OdiseeConstant.S_GROUP0, false)
        assertNotNull(connection)
        XComponent component = null
        try {
            component = use(OOoDocumentCategory) {
                templates.resolve(name).open(connection, [Hidden: true])
            } as XComponent
            body(component)
        } finally {
            if (component != null) {
                OOoDocumentCategory.close(component)
            }
            factory.repositConnection(connection)
        }
    }

    private List generate(String template, String format, String instruction) {
        service.generateDocument(caller, parse("""<odisee>
  <request name="${template}-${getName()}">
    <template name="${template}" outputFormat="${format}"/>
    <instructions>
      ${instruction}
    </instructions>
  </request>
</odisee>"""))
    }

    private static Path containerVar() {
        String configured = System.getProperty('odisee.containerVar')
        configured ? Paths.get(configured) : Paths.get('src/main/container/var').toAbsolutePath()
    }

    private static Element parse(String xml) {
        DOMBuilder.parse(new StringReader(xml)).documentElement
    }

    private static int imageCount(byte[] document) {
        zipText(document, 'content.xml').count('<draw:image')
    }

    private static String zipText(byte[] bytes, String entryName) {
        ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))
        try {
            def entry
            while ((entry = zip.nextEntry) != null) {
                if (entry.name == entryName) {
                    return new String(zip.readAllBytes(), 'UTF-8')
                }
            }
        } finally {
            zip.close()
        }
        ''
    }

    private static int pageCount(byte[] bytes) {
        def document = Loader.loadPDF(bytes)
        try {
            document.numberOfPages
        } finally {
            document.close()
        }
    }

    private static String pdfText(byte[] bytes) {
        def document = Loader.loadPDF(bytes)
        try {
            new PDFTextStripper().getText(document)
        } finally {
            document.close()
        }
    }

}
