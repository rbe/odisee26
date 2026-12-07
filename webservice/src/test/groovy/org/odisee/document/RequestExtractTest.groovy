package org.odisee.document

// id: ADR-0001

import groovy.test.GroovyTestCase
import groovy.xml.DOMBuilder
import groovy.xml.XmlSlurper
import groovy.xml.dom.DOMCategory
import groovy.xml.slurpersupport.GPathResult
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
        Map arg = RequestContext.create()
        arg.xml = XmlHelper.parseDocument(TWO_REQUESTS).documentElement
        GPathResult tree = RequestService.requestTree(arg)
        GPathResult parsed = new XmlSlurper().parseText(TWO_REQUESTS)

        assertSame(tree, RequestService.requestTree(arg))
        assertEquals(2, tree.request.size())
        assertEquals(outline(parsed), outline(tree))
        assertEquals('Two', tree.request[1].'@name'.toString())
        assertEquals('second & value', tree.request[1].instructions.userfield[0].text())
        assertEquals('', tree.request[1].'@id'.toString())
        assertEquals('', tree.request[1].template[0].'@outputPath'.toString())
        assertEquals('group0', OdiseeXmlCategory.groupOf(tree.request[0]))
        assertEquals('writers', OdiseeXmlCategory.groupOf(tree.request[1]))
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
