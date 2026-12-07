/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 *
 * rbe, 02.02.15, 18:35
 */
package org.odisee.xml

import groovy.xml.slurpersupport.GPathResult
import groovy.xml.StreamingMarkupBuilder
import groovy.xml.XmlSlurper
import groovy.xml.XmlUtil
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.AttributesImpl
import org.xml.sax.helpers.XMLFilterImpl

import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException
import javax.xml.transform.TransformerException
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.sax.SAXResult

final class XmlHelper {

    private static final DocumentBuilderFactory SECURE_FACTORY = secureFactory()

    private XmlHelper() {
        throw new AssertionError();
    }

    /**
     * A parser that does not read a DTD or an external entity.
     * A {@code DOCTYPE} is rejected.
     */
    static Document parseDocument(final String xml) throws SAXException, IOException {
        parseDocument(new StringReader(xml))
    }

    static Document parseDocument(final Reader reader) throws SAXException, IOException {
        parse(new InputSource(reader))
    }

    static Document parseDocument(final InputStream input) throws SAXException, IOException {
        parse(new InputSource(input))
    }

    static Document newDocument() {
        try {
            return SECURE_FACTORY.newDocumentBuilder().newDocument()
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException('Cannot build an XML document', e)
        }
    }

    /**
     * The tree that {@code XmlSlurper} builds, made from a parsed element.
     * No XML text is written and no text is parsed.
     */
    static GPathResult toGPath(final org.w3c.dom.Node node) {
        toGPath(null, node)
    }

    /**
     * The tree of {@code node} as the one child of a root element {@code rootName}.
     * Without a root name, {@code node} is the root.
     */
    static GPathResult toGPath(final String rootName, final org.w3c.dom.Node node) {
        final XmlSlurper slurper = new XmlSlurper()
        final XMLFilterImpl events = new XMLFilterImpl() {
            @Override
            void startDocument() {
                // The slurper gets one document start, below.
            }

            @Override
            void endDocument() {
                // The slurper gets one document end, below.
            }

            @Override
            void startElement(String uri, String localName, String qName, Attributes attributes) {
                super.startElement(uri, localName, qName, withoutDeclarations(attributes))
            }
        }
        events.setContentHandler(slurper)
        try {
            slurper.startDocument()
            if (rootName) {
                slurper.startElement('', rootName, rootName, new AttributesImpl())
            }
            TransformerFactory.newInstance().newTransformer().transform(new DOMSource(node), new SAXResult(events))
            if (rootName) {
                slurper.endElement('', rootName, rootName)
            }
            slurper.endDocument()
        } catch (TransformerException | SAXException e) {
            throw new IllegalStateException('Cannot read the request XML', e)
        }
        slurper.getDocument()
    }

    /**
     * A parser of XML text does not pass a namespace declaration as an attribute. The DOM does.
     */
    static Attributes withoutDeclarations(final Attributes attributes) {
        final AttributesImpl kept = new AttributesImpl(attributes)
        for (int i = kept.length - 1; i >= 0; i--) {
            final String qName = kept.getQName(i)
            if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI == kept.getURI(i) || qName == 'xmlns' || qName.startsWith('xmlns:')) {
                kept.removeAttribute(i)
            }
        }
        kept
    }

    private static Document parse(final InputSource source) throws SAXException, IOException {
        try {
            final DocumentBuilder builder = SECURE_FACTORY.newDocumentBuilder()
            return builder.parse(source)
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException('Cannot build an XML parser', e)
        }
    }

    private static DocumentBuilderFactory secureFactory() {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance()
        factory.setNamespaceAware(true)
        factory.setXIncludeAware(false)
        factory.setExpandEntityReferences(false)
        setFeature(factory, XMLConstants.FEATURE_SECURE_PROCESSING, true)
        setFeature(factory, 'http://apache.org/xml/features/disallow-doctype-decl', true)
        setFeature(factory, 'http://xml.org/sax/features/external-general-entities', false)
        setFeature(factory, 'http://xml.org/sax/features/external-parameter-entities', false)
        setFeature(factory, 'http://apache.org/xml/features/nonvalidating/load-external-dtd', false)
        factory
    }

    private static void setFeature(final DocumentBuilderFactory factory, final String name, final boolean value) {
        try {
            factory.setFeature(name, value)
        } catch (ParserConfigurationException ignored) {
            // A parser that does not know one feature still has the others.
        }
    }

    /**
     * Convert an XML string to a DOM element.
     * @param xml String
     * @return org.w3c.dom.Element The document element.
     */
    static Element asElement(final String xml) {
        parseDocument(xml).documentElement
    }

    /**
     *
     * @param arg
     * @return org.w3c.dom.Element The document element.
     */
    static Element asElement(final Object arg) {
        if (arg instanceof String || arg instanceof GString) {
            final String xmlString = new StreamingMarkupBuilder().bind {
                mkp.yieldUnescaped arg
            }.toString()
            parseDocument(xmlString).documentElement
        } else {
            null
        }
    }

    /**
     * Convert XML to string.
     * Uses StreamingMarkupBuilder to generate XML with correct german umlauts.
     * @param requestXML
     * @return
     */
    static String asString(final org.w3c.dom.Node requestXML) {
        //String h = XmlUtil.serialize(requestXML).split(S_NEWLINE)[0..-1].join(S_NEWLINE)
        final String h = XmlUtil.serialize(requestXML) - ~'<\\?xml.*?>'
        def builder = new StreamingMarkupBuilder()
        //builder.encoding = 'UTF-8'
        final String xml = builder.bind {
            odisee { mkp.yieldUnescaped h }
        }.toString()
        xml
    }

    /**
     *
     * @param xml
     */
    static String asString(final GPathResult xml) {
        new StreamingMarkupBuilder().bind {
            odisee {
                mkp.yieldUnescaped xml
            }
        }.toString()
    }

}
