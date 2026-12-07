/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.security

import jakarta.servlet.FilterChain
import jakarta.servlet.ServletException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter

/**
 * The second login of ADR-0003: the bearer token of the OrgMe token file logs in as the user {@code orgme}.
 * Every other bearer token goes on to the OpenID Connect check.
 */
final class OrgmeTokenFilter extends OncePerRequestFilter {

    private static final String BEARER = 'Bearer '

    private final OrgmeTokenFile tokenFile

    OrgmeTokenFilter(OrgmeTokenFile tokenFile) {
        this.tokenFile = tokenFile
    }

    static String bearerOf(HttpServletRequest request) {
        String header = request?.getHeader('Authorization')
        header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length()) ? header.substring(BEARER.length()).trim() : null
    }

    boolean carriesOrgmeToken(HttpServletRequest request) {
        tokenFile != null && tokenFile.matches(bearerOf(request))
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (carriesOrgmeToken(request)) {
            def context = SecurityContextHolder.createEmptyContext()
            context.authentication = UsernamePasswordAuthenticationToken.authenticated(OrgmeTokenFile.USER, null, [])
            SecurityContextHolder.context = context
        }
        chain.doFilter(request, response)
    }

}
