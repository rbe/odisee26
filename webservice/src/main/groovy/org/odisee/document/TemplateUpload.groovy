/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import org.odisee.api.OdiseeException
import org.odisee.io.SafePaths
import org.odisee.io.TenantPaths

import java.nio.charset.StandardCharsets
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * {@code POST /template/{name}} stores an uploaded template as the next revision
 * under {@code var/user/{user}/template/{name}/rev/}. An upload never replaces a file.
 * The kind of template comes from the {@code mimetype} entry of the file.
 */
final class TemplateUpload {

    static final int MAX_BYTES = 10 * 1024 * 1024

    static final int PAYLOAD_TOO_LARGE = 413

    private static final Map<String, String> EXTENSION_BY_MIMETYPE = [
            'application/vnd.oasis.opendocument.text-template'        : 'ott',
            'application/vnd.oasis.opendocument.spreadsheet-template' : 'ots',
            'application/vnd.oasis.opendocument.presentation-template': 'otp',
    ].asImmutable()

    private static final int MIMETYPE_MAX_BYTES = 128

    private static final int WRITE_ATTEMPTS = 5

    private TemplateUpload() {
    }

    /**
     * Reads at most {@link #MAX_BYTES} from the stream. One more byte is HTTP 413.
     */
    static byte[] readBody(InputStream body) {
        if (body == null) {
            throw new OdiseeException('The template file is missing', OdiseeException.BAD_REQUEST)
        }
        byte[] bytes = body.readNBytes(MAX_BYTES + 1)
        if (bytes.length > MAX_BYTES) {
            throw new OdiseeException("The template file is larger than ${MAX_BYTES} bytes", PAYLOAD_TOO_LARGE)
        }
        if (bytes.length == 0) {
            throw new OdiseeException('The template file is missing', OdiseeException.BAD_REQUEST)
        }
        bytes
    }

    /**
     * Writes the file as revision N + 1 of the template, where N is the highest revision on disk.
     * Returns the path of the new file.
     */
    static Path store(String user, String templateName, byte[] bytes) {
        String safeUser = TenantPaths.requireUserName(user)
        String safeName = SafePaths.requireSimpleName(templateName, 'template name')
        String extension = extensionOf(bytes)
        Path templateDir = TenantPaths.templateDir(safeUser)
        Path revDir = templateDir.resolve(safeName).resolve('rev')
        Files.createDirectories(revDir)
        Path staged = Files.createTempFile(revDir, '.upload', '.tmp')
        try {
            Files.write(staged, bytes)
            // A file that the catalog cannot read must not become the newest revision.
            TemplateCatalog.readInventory(staged)
            for (int attempt = 0; attempt < WRITE_ATTEMPTS; attempt++) {
                Path target = revDir.resolve("${nextRevision(templateDir, safeName)}.${extension}")
                try {
                    // A hard link fails when the target exists, so no upload replaces a revision.
                    return Files.createLink(target, staged)
                } catch (FileAlreadyExistsException ignored) {
                    // Another upload took this number. The next pass reads the revisions again.
                }
            }
            throw new OdiseeException("Template '${safeName}' could not get a revision number", OdiseeException.SERVER_ERROR)
        } finally {
            Files.deleteIfExists(staged)
        }
    }

    static String extensionOf(byte[] bytes) {
        String mimetype = mimetypeOf(bytes)
        String extension = EXTENSION_BY_MIMETYPE[mimetype]
        if (extension == null) {
            throw new OdiseeException('The file is not a Writer, Calc, or Impress template', OdiseeException.UNPROCESSABLE)
        }
        extension
    }

    private static String mimetypeOf(byte[] bytes) {
        try {
            new ZipInputStream(new ByteArrayInputStream(bytes)).withCloseable { ZipInputStream zip ->
                ZipEntry first = zip.nextEntry
                if (first == null || first.name != 'mimetype') {
                    return null
                }
                new String(zip.readNBytes(MIMETYPE_MAX_BYTES), StandardCharsets.US_ASCII).trim()
            }
        } catch (IOException ignored) {
            null
        }
    }

    private static int nextRevision(Path templateDir, String templateName) {
        List<String> revisions = TemplateLocator.revisions(templateDir, templateName)
        revisions ? Integer.parseInt(revisions.last()) + 1 : 1
    }

}
