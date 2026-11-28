package com.recipehub.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipehub.common.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Writes 401/403 responses from the security filter chain in the standard ApiError JSON shape. */
@Component
public class JsonSecurityHandlers {
    private final ObjectMapper mapper;

    public JsonSecurityHandlers(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public AuthenticationEntryPoint entryPoint() {
        return (req, res, ex) -> write(req, res, 401, "Unauthorized", "Authentication required");
    }

    public AccessDeniedHandler accessDenied() {
        return (req, res, ex) -> {
            String msg = ex instanceof CsrfException
                    ? "Missing or invalid CSRF token. Refresh the page and try again."
                    : "You do not have permission to perform this action";
            write(req, res, 403, "Forbidden", msg);
        };
    }

    public void write(HttpServletRequest req, HttpServletResponse res, int status, String error, String message)
            throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(res.getOutputStream(), ApiError.of(status, error, message, req.getRequestURI()));
    }
}
