package com.minilink.filter;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@WebFilter(urlPatterns = {"/api/analytics/*", "/api/tags/*"})
public class AdminAuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        String expected = System.getenv("ADMIN_TOKEN");
        if (expected == null || expected.isBlank()) {
            chain.doFilter(req, res); // shortcut: local dev without token; always set ADMIN_TOKEN on Render
            return;
        }

        HttpServletRequest httpReq = (HttpServletRequest) req;
        HttpServletResponse httpRes = (HttpServletResponse) res;
        String provided = httpReq.getHeader("X-Admin-Token");

        boolean ok = provided != null && MessageDigest.isEqual(
                expected.trim().getBytes(StandardCharsets.UTF_8),
                provided.trim().getBytes(StandardCharsets.UTF_8)
        );
        if (!ok) {
            httpRes.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            httpRes.setContentType("application/json;charset=UTF-8");
            httpRes.getWriter().write("{\"error\":\"Thiếu hoặc sai X-Admin-Token\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}