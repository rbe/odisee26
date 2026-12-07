package org.odisee.io

// id: ADR-0006

import groovy.test.GroovyTestCase
import org.odisee.document.CallbackAllowList
import org.odisee.writer.OOoImageCategory

class PublicAddressTest extends GroovyTestCase {

    private static final List<String> NOT_PUBLIC = [
            '0.0.0.0', '10.0.0.5', '127.0.0.1', '100.64.0.1', '169.254.169.254', '172.16.0.1', '172.31.255.255',
            '192.0.0.8', '192.168.1.1', '198.18.0.1', '198.19.255.255', '224.0.0.1', '255.255.255.255',
            '::', '::1', 'fe80::1', 'fec0::1', 'fc00::1', 'fd12:3456::1', 'ff02::1',
            '2001:0:0:1::1', '2002:0a00:0005::1', '2002:7f00:0001::1', '64:ff9b::a00:5', '64:ff9b::7f00:1',
            '::10.0.0.5'
    ]

    private static final List<String> PUBLIC = [
            '93.184.216.34', '203.0.113.5', '172.32.0.1', '100.128.0.1', '192.0.1.1', '198.20.0.1',
            '2606:2800:220:1::1', '2002:5db8:d822::1', '64:ff9b::5db8:d822'
    ]

    void testAnAddressThatARequestMustNotReachIsNotPublic() {
        NOT_PUBLIC.each { String text ->
            assertFalse(text, PublicAddress.isPublic(InetAddress.getByName(text)))
        }
        assertFalse(PublicAddress.isPublic(null))
    }

    void testAnInternetAddressIsPublic() {
        PUBLIC.each { String text ->
            assertTrue(text, PublicAddress.isPublic(InetAddress.getByName(text)))
        }
    }

    void testTheImageDownloadAndTheCallbackUseTheSameRule() {
        (NOT_PUBLIC + PUBLIC).each { String text ->
            InetAddress address = InetAddress.getByName(text)
            boolean isPublic = PublicAddress.isPublic(address)
            assertEquals(text, isPublic, CallbackAllowList.isPublicAddress(address))
            assertEquals(text, !isPublic, OOoImageCategory.isInternalOrReservedAddress(address))
        }
        // Before, the image download accepted these three ranges and the callback did not.
        ['192.0.0.8', '2001:0:0:1::1', '2002:0a00:0005::1'].each { String text ->
            assertTrue(text, OOoImageCategory.isInternalOrReservedAddress(InetAddress.getByName(text)))
        }
    }

}
