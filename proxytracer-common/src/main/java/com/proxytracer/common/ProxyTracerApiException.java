package com.proxytracer.common;

public final class ProxyTracerApiException extends Exception {
    private final int statusCode;
    private final String responseBody;

    public ProxyTracerApiException(String message) {
        this(message, 0, null, null);
    }

    public ProxyTracerApiException(String message, Throwable cause) {
        this(message, 0, null, cause);
    }

    public ProxyTracerApiException(String message, int statusCode, String responseBody) {
        this(message, statusCode, responseBody, null);
    }

    public ProxyTracerApiException(String message, int statusCode, String responseBody, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
        this.responseBody = responseBody == null ? "" : responseBody;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getResponseBody() {
        return responseBody;
    }

    public boolean isQuotaExceeded() {
        if (statusCode == 429 || statusCode == 402) {
            return true;
        }
        String msg = getMessage() == null ? "" : getMessage().toLowerCase();
        String body = responseBody.toLowerCase();
        return msg.contains("quota") || msg.contains("credit") || msg.contains("limit")
                || body.contains("quota") || body.contains("credit") || body.contains("limit");
    }

    public boolean isUnauthorized() {
        return statusCode == 401 || statusCode == 403;
    }
}
