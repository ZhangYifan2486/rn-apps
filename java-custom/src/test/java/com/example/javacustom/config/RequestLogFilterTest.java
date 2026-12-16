package com.example.javacustom.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestLogFilterTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void doesNotWriteSensitivePropertyRequestsToPublicRequestLogs() throws Exception {
        RequestLogFilter filter = new RequestLogFilter(temporaryDirectory);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/console/api/property/funds/page");
        request.setContextPath("/console");
        request.setRequestURI("/console/api/property/funds/page");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (servletRequest, servletResponse) -> {
            ((MockHttpServletResponse) servletResponse).setStatus(200);
        };

        filter.doFilter(request, response, chain);

        try (var files = Files.list(temporaryDirectory)) {
            assertTrue(files.findAny().isEmpty());
        }
    }
}
