package org.odisee.io

/**
 * Says if an address is on the public internet.
 * The image download and the callback use this one rule, so a request cannot reach
 * a loopback, private, link-local, shared, benchmark, multicast, or reserved address.
 * An IPv6 address that carries an IPv4 address is judged by that IPv4 address.
 */
final class PublicAddress {

    private PublicAddress() {
    }

    static boolean isPublic(InetAddress address) {
        if (address == null) {
            return false
        }
        byte[] raw = address.address
        if (raw == null) {
            return false
        }
        if (raw.length == 4) {
            return isPublicIpv4(raw)
        }
        if (raw.length == 16) {
            return isPublicIpv6(address, raw)
        }
        false
    }

    private static boolean isPublicIpv4(byte[] raw) {
        int b0 = raw[0] & 0xFF
        int b1 = raw[1] & 0xFF
        int b2 = raw[2] & 0xFF
        if (b0 == 0 || b0 == 10 || b0 == 127 || b0 >= 224) {
            return false
        }
        if (b0 == 100 && (b1 & 0xC0) == 64) {
            return false
        }
        if (b0 == 169 && b1 == 254) {
            return false
        }
        if (b0 == 172 && b1 >= 16 && b1 <= 31) {
            return false
        }
        if (b0 == 192 && b1 == 0 && b2 == 0) {
            return false
        }
        if (b0 == 192 && b1 == 168) {
            return false
        }
        if (b0 == 198 && (b1 == 18 || b1 == 19)) {
            return false
        }
        true
    }

    private static boolean isPublicIpv6(InetAddress address, byte[] raw) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return false
        }
        int b0 = raw[0] & 0xFF
        int b1 = raw[1] & 0xFF
        if ((b0 & 0xFE) == 0xFC) {
            return false
        }
        if (b0 == 0x20 && b1 == 0x01 && raw[2] == 0 && raw[3] == 0) {
            return false
        }
        if (b0 == 0x20 && b1 == 0x02) {
            return isPublicIpv4([raw[2], raw[3], raw[4], raw[5]] as byte[])
        }
        boolean zeroPrefix80 = (0..9).every { int idx -> raw[idx] == (byte) 0 }
        if (zeroPrefix80) {
            int b10 = raw[10] & 0xFF
            int b11 = raw[11] & 0xFF
            if ((b10 == 0 && b11 == 0) || (b10 == 0xFF && b11 == 0xFF)) {
                return isPublicIpv4([raw[12], raw[13], raw[14], raw[15]] as byte[])
            }
        }
        if (b0 == 0x00 && b1 == 0x64 && (raw[2] & 0xFF) == 0xFF && (raw[3] & 0xFF) == 0x9B
                && (4..11).every { int idx -> raw[idx] == (byte) 0 }) {
            return isPublicIpv4([raw[12], raw[13], raw[14], raw[15]] as byte[])
        }
        true
    }

}
