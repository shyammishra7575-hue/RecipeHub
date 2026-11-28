package com.recipehub.auth;

import com.recipehub.common.ApiError;
import com.recipehub.common.ApiException;
import com.recipehub.security.AuthCookies;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Wraps a failed refresh so the error response also expires the auth cookies. */
public class CookieClearingException extends RuntimeException {
    private final transient AuthCookies cookies;

    public CookieClearingException(RuntimeException cause, AuthCookies cookies) {
        super(cause);
        this.cookies = cookies;
    }

    @RestControllerAdvice
    @Order(Ordered.HIGHEST_PRECEDENCE)
    static class Handler {
        @ExceptionHandler(CookieClearingException.class)
        ResponseEntity<ApiError> handle(CookieClearingException ex, HttpServletRequest req) {
            HttpStatus status = ex.getCause() instanceof ApiException api ? api.getStatus() : HttpStatus.UNAUTHORIZED;
            String msg = ex.getCause() instanceof ApiException api ? api.getMessage() : "Session expired. Please sign in again.";
            return ResponseEntity.status(status)
                    .header(HttpHeaders.SET_COOKIE, ex.cookies.clearAccess().toString())
                    .header(HttpHeaders.SET_COOKIE, ex.cookies.clearRefresh().toString())
                    .body(ApiError.of(status.value(), status.getReasonPhrase(), msg, req.getRequestURI()));
        }
    }
}
