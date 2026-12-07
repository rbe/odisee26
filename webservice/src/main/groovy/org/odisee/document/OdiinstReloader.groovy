/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime

/**
 * Reloads {@code etc/odiinst} when its text changes.
 * The same JVM keeps the pool. A repeat of the same text does not rebuild it.
 * A file with the time stamp and the size of the last read is not read again.
 */
final class OdiinstReloader {

    /** A time stamp younger than this can hide a second write, so the file is read again. */
    private static final long SETTLE_MILLIS = 2000L

    private String applied

    private FileTime seenTime

    private long seenSize = -1L

    private boolean settled

    /**
     * @return the new groups, or null when {@code text} is already the pool's text
     */
    Map<String, List<InetSocketAddress>> update(String text) {
        if (text == applied) {
            return null
        }
        Map<String, List<InetSocketAddress>> groups = OdiinstParser.byGroup(OdiinstParser.parse(text))
        return groups
    }

    void markApplied(String text) {
        applied = text
    }

    /**
     * @return the attributes to pass to {@link #markSeen}, or null when the file is the one read last
     */
    BasicFileAttributes changed(Path file) {
        BasicFileAttributes now = Files.readAttributes(file, BasicFileAttributes)
        boolean same = settled && applied != null && now.lastModifiedTime() == seenTime && now.size() == seenSize
        same ? null : now
    }

    /**
     * Call after the text was read and is the pool's text. {@code read} are the attributes from before the read.
     */
    void markSeen(BasicFileAttributes read) {
        seenTime = read.lastModifiedTime()
        seenSize = read.size()
        settled = System.currentTimeMillis() - seenTime.toMillis() > SETTLE_MILLIS
    }

}
