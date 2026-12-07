/*
 * Odisee
 *
 * Copyright (C) 2011-2019 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.
 */
package org.odisee.document

import org.odisee.io.PublicAddress
import org.odisee.api.OdiseeException
import org.odisee.io.OdiseePath
import org.odisee.io.SafePaths

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Per-user callback hosts in {@code $ODISEE_HOME/etc/callback-hosts}.
 * One line is {@code username host}. A URL is posted only when its host is listed for that user
 * and is a public external host. Loopback, link-local, RFC 1918, CGNAT, ULA, and internal names
 * are rejected. {@code odictl callback-host} is the only writer.
 */
@SuppressWarnings('ReturnNullFromCatchBlock') // null means the host is not allowed.
final class CallbackAllowList {

    private CallbackAllowList() {
    }

    static Path location() {
        OdiseePath.ODISEE_HOME.resolve('etc').resolve('callback-hosts')
    }

    static Set<String> hosts(Path file, String user) {
        Set<String> names = new LinkedHashSet<>()
        if (file == null || !Files.exists(file) || user == null) {
            return names
        }
        String name
        try {
            name = SafePaths.requireSimpleName(user, 'user')
        } catch (OdiseeException ignored) {
            return names
        }
        Files.readAllLines(file, StandardCharsets.UTF_8).each { String line ->
            String trimmed = line.trim()
            if (!trimmed || trimmed.startsWith('#')) {
                return
            }
            String[] parts = trimmed.split(/\s+/)
            if (parts.length == 2 && parts[0] == name) {
                String allowed = normalizeAllowedHost(parts[1])
                if (allowed != null) {
                    names.add(allowed)
                }
            }
        }
        names
    }

    static boolean permits(String user, String url) {
        permits(url, hosts(location(), user))
    }

    static boolean permits(String url, Set<String> allowed) {
        String host = hostOf(url)
        host != null && allowed != null && allowed.contains(host)
    }

    static String hostOf(String url) {
        if (url == null || url.trim().isEmpty()) {
            return null
        }
        try {
            URI uri = new URI(url.trim())
            String scheme = uri.scheme?.toLowerCase(Locale.ROOT)
            if (scheme != 'http' && scheme != 'https') {
                return null
            }
            if (uri.userInfo != null) {
                return null
            }
            if (uri.port != -1 && (uri.port < 1 || uri.port > 65535)) {
                return null
            }
            return normalizeAllowedHost(uri.host)
        } catch (URISyntaxException ignored) {
            return null
        }
    }

    static String normalizeAllowedHost(String rawHost) {
        if (rawHost == null) {
            return null
        }
        String value = rawHost.trim()
        if (!value || value.length() > 253 || value.contains('%')) {
            return null
        }
        boolean bracketed = value.startsWith('[') && value.endsWith(']')
        String unbracketed = bracketed ? value.substring(1, value.length() - 1) : value
        if (!unbracketed || unbracketed.contains('[') || unbracketed.contains(']')) {
            return null
        }
        String lower = unbracketed.toLowerCase(Locale.ROOT)
        if (lower == 'localhost' || lower.endsWith('.localhost') || lower.endsWith('.local')) {
            return null
        }
        if (lower.contains(':')) {
            if (!(lower ==~ /[0-9a-f:.]+/)) {
                return null
            }
            try {
                InetAddress addr = InetAddress.getByName(lower)
                return isPublicAddress(addr) ? "[${lower}]".toString() : null
            } catch (UnknownHostException ignored) {
                return null
            }
        }
        if (bracketed) {
            return null
        }
        def ipv4 = (lower =~ /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/)
        if (ipv4.matches()) {
            byte[] octets = new byte[4]
            for (int i = 1; i <= 4; i++) {
                String part = ipv4.group(i)
                if (part.length() > 1 && part.startsWith('0')) {
                    return null
                }
                int n = Integer.parseInt(part)
                if (n < 0 || n > 255) {
                    return null
                }
                octets[i - 1] = (byte) n
            }
            try {
                InetAddress addr = InetAddress.getByAddress(octets)
                return isPublicAddress(addr) ? lower : null
            } catch (UnknownHostException ignored) {
                return null
            }
        }
        if (!lower.contains('.') || lower.startsWith('.') || lower.endsWith('.') || lower.contains('..')) {
            return null
        }
        String[] labels = lower.split('\\.')
        if (labels.length < 2) {
            return null
        }
        String tld = labels[labels.length - 1]
        if (tld ==~ /[0-9].*/) {
            return null
        }
        for (String label : labels) {
            if (!(label ==~ /[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?/)) {
                return null
            }
        }
        lower
    }

    static boolean isPublicAddress(InetAddress address) {
        PublicAddress.isPublic(address)
    }

}
