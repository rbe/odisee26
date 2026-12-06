/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 *
 * rbe, 16.03.17, 19:34
 */
package org.odisee.lang

final class NameHelper {

    public static final String S_DOT = ".";

    private NameHelper() {
        throw new AssertionError();
    }

    /**
     * Get name of document w/o extension.
     * @param filename
     * @return
     */
    static String getName(final String filename) {
        final String[] s = filename.split('\\.')
        s[0..s.length - 2].join(S_DOT)
    }

}
