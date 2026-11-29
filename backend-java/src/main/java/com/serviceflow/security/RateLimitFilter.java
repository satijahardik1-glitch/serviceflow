package com.serviceflow.security;

import com.serviceflow.config.AppProperties;
import com.serviceflow.web.ApiResponses;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Per-IP rate limits on the abuse-prone public endpoints. */
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(String name, int limit, long windowSeconds) {}

    private final SlidingWindowLimiter limiter;
    private final AppProperties props;

    public RateLimitFilter(SlidingWindowLimiter limiter, AppProperties props) {
        this.limiter = limiter;
        this.props = props;
    }

    private Rule ruleFor(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return null;
        }
        return switch (request.getRequestURI()) {
            case "/api/auth/login" -> new Rule("login", 30, 60);
            case "/api/auth/register" -> new Rule("register", 10, 3600);
            case "/api/services/diagnose" -> new Rule("diagnose", 60, 60);
            default -> null;
        };
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Rule rule = props.rateLimitEnabled() ? ruleFor(request) : null;
        if (rule != null && !limiter.allow(rule.name() + ":" + request.getRemoteAddr(), rule.limit(), rule.windowSeconds())) {
            response.setHeader("Retry-After", String.valueOf(rule.windowSeconds()));
            ApiResponses.error(response, 429, "Too many requests. Please try again later.");
            return;
        }
        chain.doFilter(request, response);
    }
}
