package com.example.javacustom.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IpAddressValidatorTest {

    @Test
    void acceptsIpv4AndIpv6Addresses() {
        assertTrue(IpAddressValidator.isValid("192.168.10.24"));
        assertTrue(IpAddressValidator.isValid("2001:db8::8"));
    }

    @Test
    void rejectsHostnamesMalformedAddressesAndAmbiguousIpv4() {
        assertFalse(IpAddressValidator.isValid("server.example.com"));
        assertFalse(IpAddressValidator.isValid("192.168.10.999"));
        assertFalse(IpAddressValidator.isValid("192.168.010.24"));
        assertFalse(IpAddressValidator.isValid(""));
    }
}
