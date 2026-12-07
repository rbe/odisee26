package org.odisee.document

// id: ADR-0001

import groovy.test.GroovyTestCase
import groovy.xml.DOMBuilder
import groovy.xml.XmlSlurper
import groovy.xml.dom.DOMCategory
import groovy.xml.slurpersupport.GPathResult
import org.odisee.api.OdiseeException
import org.odisee.xml.XmlHelper

import java.nio.file.Files
import java.nio.file.Path

class RequestExtractTest extends GroovyTestCase {

    void testDomRequestIsSavedWithoutAGPathCast() {
        RequestService requests = new RequestService()
        Map arg = RequestContext.create()
        arg.uniqueRequestId = UUID.randomUUID()
        arg.requestDir = Files.createTempDirectory('odisee-request')
        arg.documentDir = arg.requestDir
        arg.xml = DOMBuilder.parse(new StringReader('''<odisee>
  <request name="One">
    <template name="Letter" outputFormat="pdf"/>
    <instructions><userfield name="Hallo">client-hallo</userfield></instructions>
  </request>
</odisee>''')).documentElement
        try {
            Path file
            use(DOMCategory) {
                file = requests.extractRequestAndSaveToDisk(arg, 0)
            }
            String text = Files.readString(file)
            assertTrue(text.contains('One'))
            assertTrue(text.contains('Letter'))
            assertTrue(text.contains('client-hallo'))
        } finally {
            arg.requestDir.toFile().deleteDir()
        }
    }

    void testTheActiveRequestIsAFileOnlyWhenTheRequestFolderStays() {
        RequestService requests = new RequestService()
        Map arg = RequestContext.create()
        arg.uniqueRequestId = UUID.randomUUID()
        arg.requestDir = Files.createTempDirectory('odisee-request')
        arg.documentDir = arg.requestDir
        arg.activeIndex = 0
        arg.xml = XmlHelper.parseDocument(TWO_REQUESTS).documentElement
        try {
            use(DOMCategory) {
                assertNull(requests.saveActiveRequest(arg))
                assertEquals(0, arg.requestDir.toFile().list().length)
                arg.keepRequestFiles = true
                Path file = requests.saveActiveRequest(arg)
                assertTrue(Files.readString(file).contains('first-value'))
            }
        } finally {
            arg.requestDir.toFile().deleteDir()
        }
    }

    void testTheRequestTreeOfAParsedElementEqualsTheTreeOfItsText() {
        GPathResult tree = XmlHelper.toGPath(XmlHelper.parseDocument(TWO_REQUESTS).documentElement)
        GPathResult parsed = new XmlSlurper().parseText(TWO_REQUESTS)

        assertEquals(2, tree.request.size())
        assertEquals(outline(parsed), outline(tree))
        assertEquals('second & value', tree.request[1].instructions.userfield[0].text())
        assertEquals('', tree.request[1].'@id'.toString())
        assertEquals('', tree.request[1].template[0].'@outputPath'.toString())
    }

    void testTheRequestTreeHoldsTheActiveRequestWithLaterChangesOfTheElement() {
        Map arg = RequestContext.create()
        arg.xml = XmlHelper.parseDocument(TWO_REQUESTS).documentElement
        GPathResult parsed = new XmlSlurper().parseText(TWO_REQUESTS)

        arg.activeIndex = 0
        GPathResult first = RequestService.requestTree(arg)
        assertEquals(1, first.request.size())
        assertEquals('One', first.request[0].'@name'.toString())
        assertEquals('group0', OdiseeXmlCategory.groupOf(first.request[0]))
        assertEquals(outline(parsed.request[0]), outline(first.request[0]))

        // TemplateService writes the path of the template into the element of each request.
        arg.activeIndex = 1
        use(DOMCategory) {
            arg.xml.request[1].template[0].setAttribute('path', '/somewhere/Letter.ott')
        }
        GPathResult second = RequestService.requestTree(arg)
        assertEquals(1, second.request.size())
        assertEquals('Two', second.request[0].'@name'.toString())
        assertEquals('/somewhere/Letter.ott', second.request[0].template[0].'@path'.toString())
        assertEquals('writers', OdiseeXmlCategory.groupOf(second.request[0]))

        arg.activeIndex = 2
        try {
            RequestService.requestTree(arg)
            fail('there is no third request')
        } catch (OdiseeException e) {
            assertEquals(OdiseeException.BAD_REQUEST, e.httpStatus)
        }
    }

    private static String outline(GPathResult node) {
        StringBuilder text = new StringBuilder()
        node.depthFirst().each { child ->
            text << child.name() << child.attributes().sort() << child.localText() << '\n'
        }
        text.toString()
    }

    private static final String TWO_REQUESTS = """<odisee xmlns="http://xmlns.odisee.de/v2/request">
  <request name="One">
    <template name="Letter" outputFormat="pdf"/>
    <instructions><userfield name="Hallo">first-value</userfield></instructions>
  </request>
  <request name="Two" xmlns:x="urn:x" x:y="1">
    <group name="writers"/>
    <template name="Letter" outputFormat="pdf"/>
    <instructions>
      <userfield name="Hallo">second &amp; value</userfield>
      <texttable name="Tabelle1" coordinate="A1"><![CDATA[a < b]]></texttable>
    </instructions>
  </request>
</odisee>"""

}
