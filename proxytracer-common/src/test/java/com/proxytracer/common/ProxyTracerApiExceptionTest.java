package com.proxytracer.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProxyTracerApiExceptionTest {

    @Test
    void testQuotaExceededByStatusCode() {
        ProxyTracerApiException ex429 = new ProxyTracerApiException("Too many requests", 429, "{\"error\":\"Quota exceeded\"}");
        assertTrue(ex429.isQuotaExceeded());
        assertEquals(429, ex429.getStatusCode());
        assertEquals("{\"error\":\"Quota exceeded\"}", ex429.getResponseBody());

        ProxyTracerApiException ex402 = new ProxyTracerApiException("Payment Required", 402, "Out of credits");
        assertTrue(ex402.isQuotaExceeded());
    }

    @Test
    void testQuotaExceededByMessageBody() {
        ProxyTracerApiException ex = new ProxyTracerApiException("Request failed", 500, "{\"message\":\"Monthly credit limit reached\"}");
        assertTrue(ex.isQuotaExceeded());
    }

    @Test
    void testUnauthorized() {
        ProxyTracerApiException ex401 = new ProxyTracerApiException("Unauthorized", 401, "Invalid token");
        assertTrue(ex401.isUnauthorized());
        assertFalse(ex401.isQuotaExceeded());

        ProxyTracerApiException ex403 = new ProxyTracerApiException("Forbidden", 403, "Forbidden");
        assertTrue(ex403.isUnauthorized());
    }
}
