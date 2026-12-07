/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.security

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.odisee.api.ErrorBody
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain

/**
 * Bearer JWT against {@code $ODISEE_HOME/etc/oidc}. Embedded Tomcat stays.
 * When {@code ORGME_TOKEN_FILE} is set, the token of that file is a second login as the user {@code orgme}.
 * {@code GET /ready} is anonymous. There is no HTTP Basic login.
 * A request without a login gets HTTP 401, {@code WWW-Authenticate: Bearer}, and the error body.
 */
@Configuration
@EnableWebSecurity
class OdiseeSecurityConfiguration {

    /**
     * Stops Boot from generating a local password. Passwords are not an Odisee login.
     */
    @Bean
    UserDetailsService noPasswordUsers() {
        return { String username ->
            throw new UsernameNotFoundException(username ?: '')
        } as UserDetailsService
    }

    /**
     * Reads or creates the OrgMe token file at start. An open file stops the start.
     * The filter is no bean, so that the servlet container does not run it outside this chain.
     */
    @Bean
    SecurityFilterChain odiseeSecurity(HttpSecurity http) throws Exception {
        OrgmeTokenFilter orgmeTokenFilter = new OrgmeTokenFilter(OrgmeTokenFile.fromEnvironment())
        AuthenticationEntryPoint noLogin = noLoginEntryPoint()
        http
                .csrf { it.disable() }
                .anonymous { it.disable() }
                .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
                .exceptionHandling { it.authenticationEntryPoint(noLogin) }
                .addFilterBefore(orgmeTokenFilter, BearerTokenAuthenticationFilter)
                .oauth2ResourceServer { oauth2 ->
                    oauth2.authenticationEntryPoint(noLogin)
                    oauth2.bearerTokenResolver(bearerTokenResolver(orgmeTokenFilter))
                    oauth2.jwt { jwt ->
                        jwt.decoder(new MachineJwtDecoder())
                        jwt.jwtAuthenticationConverter(new MachineJwtAuthenticationConverter())
                    }
                }
                .authorizeHttpRequests { auth ->
                    auth.requestMatchers(HttpMethod.GET, '/ready', '/ready/**').permitAll()
                    auth.anyRequest().authenticated()
                }
        http.build()
    }

    /**
     * {@code GET /ready} does not read Authorization. A probe stays anonymous.
     * The OrgMe token is not a JWT, so the OpenID Connect check does not read it.
     */
    static BearerTokenResolver bearerTokenResolver(OrgmeTokenFilter orgmeTokenFilter) {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver()
        return { HttpServletRequest request ->
            anonymousReady(request) || orgmeTokenFilter?.carriesOrgmeToken(request) ? null : delegate.resolve(request)
        } as BearerTokenResolver
    }

    /**
     * HTTP 401 with {@code WWW-Authenticate: Bearer} and the error body. The answer names no reason.
     */
    static AuthenticationEntryPoint noLoginEntryPoint() {
        return { HttpServletRequest request, HttpServletResponse response, exception ->
            response.status = HttpServletResponse.SC_UNAUTHORIZED
            response.setHeader('WWW-Authenticate', 'Bearer')
            response.contentType = ErrorBody.CONTENT_TYPE
            response.writer.write(ErrorBody.json(HttpServletResponse.SC_UNAUTHORIZED, ErrorBody.NO_LOGIN_TEXT))
            response.writer.flush()
        } as AuthenticationEntryPoint
    }

    static boolean anonymousReady(HttpServletRequest request) {
        if (request == null || !'GET'.equalsIgnoreCase(request.method)) {
            return false
        }
        String path = request.servletPath
        if (!path) {
            path = request.pathInfo
        }
        if (!path) {
            String uri = request.requestURI ?: ''
            String context = request.contextPath ?: ''
            path = context && uri.startsWith(context) ? uri.substring(context.length()) : uri
        }
        path == '/ready' || (path != null && path.startsWith('/ready/'))
    }

}
