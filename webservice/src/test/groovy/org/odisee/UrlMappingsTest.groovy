package org.odisee

// id: ADR-0001

import grails.core.DefaultGrailsApplication
import grails.core.GrailsApplication
import grails.web.mapping.UrlMappingInfo
import groovy.test.GroovyTestCase
import org.grails.web.mapping.DefaultUrlMappingEvaluator
import org.grails.web.mapping.DefaultUrlMappingsHolder
import org.springframework.context.support.StaticApplicationContext

/**
 * A path variable of a route reaches its action.
 */
class UrlMappingsTest extends GroovyTestCase {

    private DefaultUrlMappingsHolder routes

    @Override
    protected void setUp() {
        StaticApplicationContext context = new StaticApplicationContext()
        context.beanFactory.registerSingleton(GrailsApplication.APPLICATION_ID, new DefaultGrailsApplication())
        DefaultUrlMappingEvaluator evaluator = new DefaultUrlMappingEvaluator(context)
        routes = new DefaultUrlMappingsHolder(evaluator.evaluateMappings(UrlMappings.mappings))
    }

    void testTemplateRoutesNameTheTemplate() {
        assertRoute('GET', '/template/Letter', 'template', 'show', [name: 'Letter'])
        assertRoute('POST', '/template/Letter', 'template', 'upload', [name: 'Letter'])
    }

    void testJobRoutesNameTheJob() {
        assertRoute('GET', '/document/jobs/42', 'document', 'showJob', [id: '42'])
        assertRoute('GET', '/jobs/42', 'document', 'showJobState', [id: '42'])
    }

    private void assertRoute(String method, String uri, String controller, String action, Map variables) {
        UrlMappingInfo[] matches = routes.matchAll(uri, method)
        assertEquals("${method} ${uri}".toString(), 1, matches.length)
        assertEquals(controller, matches[0].controllerName)
        assertEquals(action, matches[0].actionName)
        variables.each { String name, String value -> assertEquals(value, matches[0].parameters[name]) }
    }

}
