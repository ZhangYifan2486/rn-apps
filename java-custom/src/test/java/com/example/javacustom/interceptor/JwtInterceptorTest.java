package com.example.javacustom.interceptor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtInterceptorTest {

    @Test
    void allowsStaffTaskWorkButBlocksAdministrativeEndpoints() {
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("POST", "/api/tasks"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/projects/3/tasks"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("POST", "/api/staff/password"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/staff/navigation"));
        assertFalse(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/staff/page"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("POST", "/api/property/funds"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/visitor/page"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/visit-form/page"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/nfc-device/page"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/products/page"));
        assertTrue(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/inventory/page"));
        assertFalse(JwtInterceptor.isStaffEndpointAllowed("GET", "/api/admin/page"));
    }
}
