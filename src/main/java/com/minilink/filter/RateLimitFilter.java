package com.minilink.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.minilink.service.RateLimitService;
import com.minilink.service.RateLimitService.RateLimitResult;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

@WebFilter("/api/urls")
public class RateLimitFilter implements Filter {
    private final RateLimitService rateLimitService = new RateLimitService();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest req) || !(response instanceof HttpServletResponse resp)) {
            chain.doFilter(request, response);
            return;
        }

        if (!"POST".equalsIgnoreCase(req.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        String clientIp = req.getRemoteAddr();
        RateLimitResult result = rateLimitService.check(clientIp);

        resp.setHeader("X-RateLimit-Limit", String.valueOf(result.limit()));
        resp.setHeader("X-RateLimit-Remaining", String.valueOf(result.remaining()));

        if (!result.allowed()) {
            resp.setStatus(429);
            resp.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
            resp.setContentType("application/json; charset=UTF-8");
            objectMapper.writeValue(resp.getWriter(), Map.of(
                    "error", "Bạn đã tạo quá nhiều link. Vui lòng thử lại sau " + result.retryAfterSeconds() + " giây.",
                    "retryAfterSeconds", result.retryAfterSeconds()
            ));
            return;
        }

        chain.doFilter(request, response);
    }
}