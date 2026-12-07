package org.odisee

class UrlMappings {

    static mappings = {
        // No view file exists, so this mapping answers with the error page of the servlet container.
        '500'(view: '/error')
        '/ready'(controller: 'ready', action: 'index')
        '/template/$name'(controller: 'template', action: 'show', method: 'GET')
        '/document/generate'(controller: 'document', action: 'generate')
        "/document/generate/$id?"(controller: 'document', action: 'generate')
        '/document/jobs'(controller: 'document', action: 'submitJob', method: 'POST')
        '/document/jobs/$id'(controller: 'document', action: 'showJob', method: 'GET')
    }

}
