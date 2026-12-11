package com.voting.system.exception;

import java.time.Instant;
import java.util.Map;

public record ApiErrorResponse(
    Instant timestamp,
    int status,
    String errorCode,
    String message,
    String path,
    Map<String, String> fieldErrors
) {
    public ApiErrorResponse(int status, String errorCode, String message, String path) {
        this(Instant.now(), status, errorCode, message, path, null);
    }

    public ApiErrorResponse(int status, String errorCode, String message, String path, Map<String, String> fieldErrors) {
        this(Instant.now(), status, errorCode, message, path, fieldErrors);
    }
}
