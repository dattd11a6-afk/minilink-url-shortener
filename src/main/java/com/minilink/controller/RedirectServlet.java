package com.minilink.controller;

import com.minilink.async.ClickEventExecutor;
import com.minilink.model.ClickEvent;
import com.minilink.model.Url;
import com.minilink.repository.UrlRepository;
import com.minilink.service.RedirectService;
import com.minilink.service.RedirectService.Resolution;
import com.minilink.util.HashUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet("/s/*")
public class RedirectServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(RedirectServlet.class);
    private final RedirectService redirectService = new RedirectService(new UrlRepository());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String pathInfo = req.getPathInfo();
        if (pathInfo == null || pathInfo.length() <= 1) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thiếu mã short code");
            return;
        }

        String shortCode = pathInfo.substring(1);
        if (shortCode.contains("/") || shortCode.isBlank()) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Short code không hợp lệ");
            return;
        }

        try {
            Resolution resolution = redirectService.resolve(shortCode);
            switch (resolution.status()) {
                case NOT_FOUND -> resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Link không tồn tại");
                case GONE -> resp.sendError(HttpServletResponse.SC_GONE, "Link đã hết hạn hoặc bị vô hiệu hóa");
                case OK -> {
                    Url url = resolution.url();
                    int status = (url.getRedirectType() == 301)
                            ? HttpServletResponse.SC_MOVED_PERMANENTLY
                            : HttpServletResponse.SC_FOUND;
                    if (status == HttpServletResponse.SC_FOUND) {
                        resp.setHeader("Cache-Control", "no-store");
                    }
                    resp.setStatus(status);
                    resp.setHeader("Location", url.getOriginalUrl());

                    String referer = req.getHeader("Referer");
                    if (referer != null && referer.length() > 2048) {
                        referer = referer.substring(0, 2048);
                    }
                    ClickEventExecutor.submit(new ClickEvent(
                            url.getId(),
                            referer,
                            req.getHeader("User-Agent"),
                            HashUtil.hashIp(req.getRemoteAddr())
                    ));
                }
            }
        } catch (SQLException e) {
            logger.error("Failed to resolve shortCode={}", shortCode, e);
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi hệ thống");
        }
    }
}