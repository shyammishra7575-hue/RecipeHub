package com.recipehub.security;

import com.recipehub.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Applies per-client limits to sensitive endpoints: authentication, AI and uploads. */
public class RateLimitFilter extends OncePerRequestFilter {
    private final RateLimiter limiter;
    private final AppProperties.RateLimit props;
    private final JsonSecurityHandlers json;

    public RateLimitFilter(RateLimiter limiter, AppProperties.RateLimit props, JsonSecurityHandlers json) {
        this.limiter = limiter;
        this.props = props;
        this.json = json;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !props.enabled() || !"POST".equals(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        String bucket = null;
        int limit = 0;
        if (path.equals("/api/v1/auth/login") || path.equals("/api/v1/auth/register")) {
            bucket = "auth";
            limit = props.authPerMinute();
        } else if (path.equals("/api/v1/auth/refresh")) {
            bucket = "refresh";
            limit = props.authPerMinute() * 3;
        } else if (path.startsWith("/api/v1/ai/")) {
            bucket = "ai";
            limit = props.aiPerMinute();
        } else if (path.equals("/api/v1/images")) {
            bucket = "upload";
            limit = props.uploadPerMinute();
        }
        if (bucket != null) {
            // getRemoteAddr honours X-Forwarded-For only because server.forward-headers-strategy=framework
            // and the backend is reachable solely through the trusted Nginx proxy in Docker Compose.
            long retryAfter = limiter.tryAcquire(bucket + ":" + request.getRemoteAddr(), limit);
            if (retryAfter > 0) {
                response.setHeader("Retry-After", String.valueOf(retryAfter));
                json.write(request, response, 429, "Too Many Requests",
                        "Too many requests. Please wait " + retryAfter + " seconds and try again.");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
