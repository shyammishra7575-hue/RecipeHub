package com.recipehub.common;

import java.time.Instant;
import java.util.List;

/** Consistent error body returned by every failing API call. Never contains stack traces. */
public record ApiError(Instant timestamp, int status, String error, String message, String path,
                       List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {}

    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, null);
    }
}
