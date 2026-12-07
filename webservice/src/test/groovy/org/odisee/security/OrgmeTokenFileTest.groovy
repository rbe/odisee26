package org.odisee.security

// id: ADR-0003

import groovy.test.GroovyTestCase

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

class OrgmeTokenFileTest extends GroovyTestCase {

    private Path dir

    @Override
    protected void setUp() {
        dir = Files.createTempDirectory('orgme-token-file')
    }

    @Override
    protected void tearDown() {
        dir.toFile().deleteDir()
    }

    void testAMissingFileGetsANewTokenWithModeOwnerOnly() {
        Path file = dir.resolve('odisee26').resolve('token')

        OrgmeTokenFile tokenFile = OrgmeTokenFile.loadOrCreate(file)

        String text = Files.readString(file)
        assertTrue(text ==~ /[0-9a-f]{64}\n/)
        assertEquals('rw-------', PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
        assertTrue(tokenFile.matches(text.trim()))
        assertFalse(tokenFile.matches(text.trim().toUpperCase()))
        assertFalse(tokenFile.matches(null))
        assertFalse(tokenFile.matches(''))
    }

    void testAnExistingFileKeepsItsToken() {
        Path file = dir.resolve('token')
        Files.writeString(file, 'b' * 64 + '\n')
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString('rw-------'))

        assertTrue(OrgmeTokenFile.loadOrCreate(file).matches('b' * 64))
        assertEquals('b' * 64 + '\n', Files.readString(file))
    }

    void testAFileThatOthersCanReadOrWriteIsRefused() {
        Path file = dir.resolve('token')
        Files.writeString(file, 'c' * 64 + '\n')
        ['rw-r-----', 'rw----r--', 'rw--w----', 'rw-------'].each { String mode ->
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString(mode))
            if (mode == 'rw-------') {
                assertTrue(OrgmeTokenFile.loadOrCreate(file).matches('c' * 64))
            } else {
                String message = shouldFail(IllegalStateException) {
                    OrgmeTokenFile.loadOrCreate(file)
                }
                assertTrue(message.contains(file.toString()))
                assertTrue(message.contains('0600'))
            }
        }
    }

    void testAnEmptyFileIsRefused() {
        Path file = dir.resolve('token')
        Files.writeString(file, '\n')
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString('rw-------'))
        shouldFail(IllegalStateException) {
            OrgmeTokenFile.loadOrCreate(file)
        }
    }

    void testNoVariableMeansNoOrgmeLogin() {
        System.clearProperty(OrgmeTokenFile.VARIABLE)
        assertNull(OrgmeTokenFile.fromEnvironment())
        assertFalse(new OrgmeTokenFilter(null).carriesOrgmeToken(null))
    }

}
