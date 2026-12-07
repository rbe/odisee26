package org.odisee

class UrlMappings {

    static mappings = {
        // No view file exists. With these two mappings the servlet container writes its error page.
        // Without the mapping of 404, an unknown path gets status 404 and an empty body.
        '500'(view: '/error')
        '404'(view: '/notFound')
        '/ready'(controller: 'ready', action: 'index')
        '/health'(controller: 'health', action: 'index', method: 'GET')
        '/jobs/$id'(controller: 'document', action: 'showJobState', method: 'GET')
        '/template/$name'(controller: 'template', action: 'show', method: 'GET')
        '/template/$name'(controller: 'template', action: 'upload', method: 'POST')
        '/document/generate'(controller: 'document', action: 'generate')
        "/document/generate/$id?"(controller: 'document', action: 'generate')
        '/document/jobs'(controller: 'document', action: 'submitJob', method: 'POST')
        '/document/jobs/$id'(controller: 'document', action: 'showJob', method: 'GET')
    }

}
