/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.security

import java.nio.charset.StandardCharsets
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * The token file of OrgMe (rule 5 of rbe/orgme-contract). {@code ORGME_TOKEN_FILE} names it.
 * A missing file gets a new token with mode 0600. A file that another user can read or write
 * stops the start. The token logs in as the one fixed user {@link #USER}.
 */
final class OrgmeTokenFile {

    static final String VARIABLE = 'ORGME_TOKEN_FILE'

    static final String USER = 'orgme'

    private static final int TOKEN_BYTES = 32

    private static final Set<PosixFilePermission> OTHER_ACCESS = EnumSet.of(
            PosixFilePermission.GROUP_READ, PosixFilePermission.GROUP_WRITE,
            PosixFilePermission.OTHERS_READ, PosixFilePermission.OTHERS_WRITE)

    private final byte[] token

    private OrgmeTokenFile(String token) {
        this.token = token.getBytes(StandardCharsets.UTF_8)
    }

    /**
     * The environment value wins over the system property of the same name.
     * Returns {@code null} when neither is set: then OrgMe has no login.
     */
    static OrgmeTokenFile fromEnvironment() {
        String value = System.getenv(VARIABLE)?.trim() ?: System.getProperty(VARIABLE)?.trim()
        value ? loadOrCreate(Path.of(value)) : null
    }

    static OrgmeTokenFile loadOrCreate(Path file) {
        if (!Files.exists(file)) {
            createWithNewToken(file)
        }
        refuseOpenFile(file)
        String token = Files.readString(file, StandardCharsets.UTF_8).strip()
        if (!token) {
            throw new IllegalStateException("The token file ${file} holds no token.")
        }
        new OrgmeTokenFile(token)
    }

    /**
     * Compares in constant time.
     */
    boolean matches(String presented) {
        presented != null && MessageDigest.isEqual(token, presented.getBytes(StandardCharsets.UTF_8))
    }

    private static void createWithNewToken(Path file) {
        byte[] bytes = new byte[TOKEN_BYTES]
        new SecureRandom().nextBytes(bytes)
        if (file.parent != null) {
            Files.createDirectories(file.parent)
        }
        try {
            Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString('rw-------')))
        } catch (FileAlreadyExistsException ignored) {
            // Another process wrote the file first. Its token is read below.
            return
        }
        Files.writeString(file, HexFormat.of().formatHex(bytes) + '\n', StandardCharsets.UTF_8)
    }

    private static void refuseOpenFile(Path file) {
        if (Files.getPosixFilePermissions(file).any { OTHER_ACCESS.contains(it) }) {
            throw new IllegalStateException("The token file ${file} is open to other users. Set its mode to 0600.")
        }
    }

}
