package org.odisee.security

// id: ADR-0003

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

import groovy.test.GroovyAssert
import groovy.test.GroovyTestCase
import org.springframework.beans.factory.BeanCreationException
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockServletContext
import org.odisee.document.PathTree
import org.odisee.io.OdiseePath
import org.odisee.io.TenantPaths
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext
import org.springframework.web.servlet.config.annotation.EnableWebMvc

import org.springframework.security.core.context.SecurityContextHolder

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions


class OdiseeSecurityConfigurationTest extends GroovyTestCase {

    private AnnotationConfigWebApplicationContext context

    private MockMvc mvc

    private FakeMachineToken fake

    private String adaToken

    private Path tokenDir

    @Override
    protected void setUp() {
        Files.deleteIfExists(OidcFile.location())
        PathTree.delete(OdiseePath.ODISEE_VAR.resolve('user').resolve('ada'))
        TenantPaths.createDirectories('ada')
        fake = FakeMachineToken.start()
        fake.writeBinding()
        adaToken = fake.sign(
                azp: 'ada',
                client_id: 'ada',
                preferred_username: 'bob',
                sub: 'bob',
                user: 'carol'
        )
        startContext()
    }

    private void startContext() {
        context?.close()
        context = new AnnotationConfigWebApplicationContext()
        context.setServletContext(new MockServletContext())
        context.register(SecurityProbeConfig)
        context.refresh()
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(SecurityMockMvcConfigurers.springSecurity()).build()
    }

    private String startWithOrgmeToken() {
        tokenDir = Files.createTempDirectory('orgme-token')
        Path file = tokenDir.resolve('token')
        System.setProperty(OrgmeTokenFile.VARIABLE, file.toString())
        startContext()
        Files.readString(file).trim()
    }

    @Override
    protected void tearDown() {
        System.clearProperty(OrgmeTokenFile.VARIABLE)
        tokenDir?.toFile()?.deleteDir()
        context?.close()
        fake?.stop()
        Files.deleteIfExists(OidcFile.location())
        PathTree.delete(OdiseePath.ODISEE_VAR.resolve('user').resolve('ada'))
    }

    void testReadyStaysAnonymous() {
        mvc.perform(get('/ready')).andExpect(status().isOk())
        mvc.perform(get('/ready').header('Authorization', 'Bearer not-a-token')).andExpect(status().isOk())
    }

    void testTemplateWithoutLoginIs401() {
        mvc.perform(get('/template/Letter')).andExpect(status().isUnauthorized())
    }

    void testTemplateWithLoginIsAllowed() {
        mvc.perform(get('/template/Letter').header('Authorization', "Bearer ${adaToken}")).andExpect(status().isOk())
    }

    void testGenerateWithoutLoginIs401() {
        mvc.perform(post('/document/generate')).andExpect(status().isUnauthorized())
    }

    void testGenerateWithLoginIsTheClientId() {
        mvc.perform(post('/document/generate').header('Authorization', "Bearer ${adaToken}"))
                .andExpect(status().isOk())
                .andExpect(content().string('ada'))
    }

    void testJobWithoutLoginIs401() {
        mvc.perform(post('/document/jobs')).andExpect(status().isUnauthorized())
        mvc.perform(get('/document/jobs/abc')).andExpect(status().isUnauthorized())
    }

    void testJobWithLoginIsAllowed() {
        mvc.perform(post('/document/jobs').header('Authorization', "Bearer ${adaToken}"))
                .andExpect(status().isAccepted())
                .andExpect(content().string('ada'))
        mvc.perform(get('/document/jobs/abc').header('Authorization', "Bearer ${adaToken}")).andExpect(status().isOk())
    }

    void testNoLoginAnswersTheErrorBodyAndTheBearerChallenge() {
        mvc.perform(get('/health'))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string('WWW-Authenticate', 'Bearer'))
                .andExpect(content().string('{"error":"Authentication required"}'))
    }

    void testTheOrgmeTokenLogsInAsTheUserOrgme() {
        String token = startWithOrgmeToken()

        mvc.perform(post('/document/generate').header('Authorization', "Bearer ${token}"))
                .andExpect(status().isOk())
                .andExpect(content().string(OrgmeTokenFile.USER))
        mvc.perform(get('/health').header('Authorization', "Bearer ${token}"))
                .andExpect(status().isOk())
    }

    void testWithTheOrgmeTokenFileTheOpenIdConnectLoginStillWorks() {
        startWithOrgmeToken()

        mvc.perform(post('/document/generate').header('Authorization', "Bearer ${adaToken}"))
                .andExpect(status().isOk())
                .andExpect(content().string('ada'))
        mvc.perform(get('/ready')).andExpect(status().isOk())
    }

    void testAWrongOrgmeTokenIs401() {
        String token = startWithOrgmeToken()

        mvc.perform(get('/health').header('Authorization', "Bearer ${token}x"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string('WWW-Authenticate', 'Bearer'))
                .andExpect(content().string('{"error":"Authentication required"}'))
        mvc.perform(get('/health')).andExpect(status().isUnauthorized())
    }

    void testAnOpenTokenFileStopsTheStart() {
        tokenDir = Files.createTempDirectory('orgme-token')
        Path file = tokenDir.resolve('token')
        Files.writeString(file, 'a' * 64 + '\n')
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString('rw-r--r--'))
        System.setProperty(OrgmeTokenFile.VARIABLE, file.toString())
        Throwable error = GroovyAssert.shouldFail(BeanCreationException) {
            startContext()
        }
        while (error.cause != null && !(error instanceof IllegalStateException)) {
            error = error.cause
        }
        assertTrue(error.message.contains('Set its mode to 0600'))
    }

    void testUiClientUsesTheLoggedInUsername() {
        String token = fake.sign(azp: 'odisee-ui', preferred_username: 'ada', sub: 'not-ada')
        mvc.perform(post('/document/generate').header('Authorization', "Bearer ${token}"))
                .andExpect(status().isOk())
                .andExpect(content().string('ada'))
    }

    void testGenerateRejectsATokenForADifferentAudience() {
        String token = fake.sign(azp: 'ada', aud: 'account', preferred_username: 'ada')
        mvc.perform(post('/document/generate').header('Authorization', "Bearer ${token}"))
                .andExpect(status().isUnauthorized())
    }

    @Configuration
    @EnableWebMvc
    @Import(OdiseeSecurityConfiguration)
    static class SecurityProbeConfig {
        @Bean
        ProbeController probeController() {
            new ProbeController()
        }
    }

    @RestController
    static class ProbeController {
        @GetMapping('/ready')
        String ready() {
            'ready'
        }

        @GetMapping('/template/{name}')
        String template() {
            'catalog'
        }

        @PostMapping(path = '/document/generate', produces = 'text/plain')
        String generate() {
            caller()
        }

        @PostMapping(path = '/document/jobs', produces = 'text/plain')
        @ResponseStatus(HttpStatus.ACCEPTED)
        String submitJob() {
            caller()
        }

        private static String caller() {
            SecurityContextHolder.context?.authentication?.name
        }

        @GetMapping('/document/jobs/{id}')
        String showJob() {
            'job'
        }

        @GetMapping('/health')
        String health() {
            caller()
        }
    }

}
