/*
 * Odisee(R)
 *
 * Copyright (C) 2011-2015 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Alle Rechte vorbehalten. Nutzung unterliegt Lizenzbedingungen.
 * All rights reserved. Use is subject to license terms.
 *
 * rbe, 02.02.15 18:36
 */
package org.odisee.ooo.process

import org.odisee.io.OdiseePath

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class OOoInstallation {

    private static final String SOFFICE_PROGRAM_DIR = 'program'
    private static final String SOFFICE_BIN = 'soffice.bin'

    /**
     * Recurse a directory and look for all files with a certain name.
     */
    private List look(String pat, File dir, List result = []) {
        dir.listFiles().each {
            if (it.isDirectory() /* JDK7 && !it.isSymbolicLink()*/) {
                look(pat, it, result)
            } else if (it.name ==~ pat) {
                result << it
            }
        }
        result
    }

    /**
     * Find a LibreOffice installation on Linux.
     * @return List < File >  Path to installation (program/ folder), or null.
     */
    List<File> findOOoInstallation() {
        // Check environment variable OOO_HOME
        if (OdiseePath.OOO_HOME) {
            Path program = Paths.get(OdiseePath.OOO_HOME, SOFFICE_PROGRAM_DIR)
            if (Files.exists(program)) {
                return [program.toFile()]
            }
        }
        // Look for the soffice executable in /usr/lib and /opt
        List<File> found = ['/usr/lib', '/opt'].collectMany { String folder ->
            look(SOFFICE_BIN, new File(folder))
        }
        found ? found*.parentFile : null
    }

}
