package com.rustdesk.rewrite.net;

public final class DirectAddressTest {
    public static void main(String[] args) {
        bareIpv4UsesDefaultDirectPort();
        explicitIpv4PortIsPreserved();
        bareIpv6UsesDefaultDirectPort();
        bracketedIpv6PortIsPreserved();
        domainWithPortIsPreserved();
        invalidPortIsRejected();
        lineBreaksAreRejected();
    }

    private static void bareIpv4UsesDefaultDirectPort() {
        DirectAddress address = DirectAddress.parse("172.16.192.130");

        TestSupport.assertEquals("172.16.192.130", address.host(), "host");
        TestSupport.assertEquals(21118, address.port(), "port");
        TestSupport.assertEquals("172.16.192.130:21118", address.endpoint(), "endpoint");
    }

    private static void explicitIpv4PortIsPreserved() {
        DirectAddress address = DirectAddress.parse("172.16.192.130:22000");

        TestSupport.assertEquals("172.16.192.130", address.host(), "host");
        TestSupport.assertEquals(22000, address.port(), "port");
        TestSupport.assertEquals("172.16.192.130:22000", address.endpoint(), "endpoint");
    }

    private static void bareIpv6UsesDefaultDirectPort() {
        DirectAddress address = DirectAddress.parse("2001:db8::1");

        TestSupport.assertEquals("2001:db8::1", address.host(), "host");
        TestSupport.assertEquals(21118, address.port(), "port");
        TestSupport.assertEquals("[2001:db8::1]:21118", address.endpoint(), "endpoint");
    }

    private static void bracketedIpv6PortIsPreserved() {
        DirectAddress address = DirectAddress.parse("[2001:db8::1]:22000");

        TestSupport.assertEquals("2001:db8::1", address.host(), "host");
        TestSupport.assertEquals(22000, address.port(), "port");
        TestSupport.assertEquals("[2001:db8::1]:22000", address.endpoint(), "endpoint");
    }

    private static void domainWithPortIsPreserved() {
        DirectAddress address = DirectAddress.parse("win-vm.local:21119");

        TestSupport.assertEquals("win-vm.local", address.host(), "host");
        TestSupport.assertEquals(21119, address.port(), "port");
        TestSupport.assertEquals("win-vm.local:21119", address.endpoint(), "endpoint");
    }

    private static void invalidPortIsRejected() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> DirectAddress.parse("172.16.192.130:70000"),
                "port range");
    }

    private static void lineBreaksAreRejected() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> DirectAddress.parse("172.16.192.130\nprofile-name=evil:21118"),
                "host line break");
    }
}
