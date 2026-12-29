package com.minilink.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minilink.repository.TagRepository;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@WebServlet("/api/tags/*")
public class TagServlet extends HttpServlet {
    private static final int MYSQL_DUPLICATE_KEY = 1062;
    private static final Logger logger = LoggerFactory.getLogger(TagServlet.class);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TagRepository tagRepository = new TagRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String code = req.getParameter("code");
        try {
            if (code != null && !code.isBlank()) {
                objectMapper.writeValue(resp.getWriter(), tagRepository.getTagIdsForUrl(code.trim()));
            } else {
                objectMapper.writeValue(resp.getWriter(), tagRepository.listAll());
            }
        } catch (SQLException e) {
            logger.error("Tag GET failed", e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi tải danh sách thẻ");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        try {
            JsonNode body = objectMapper.readTree(req.getInputStream());
            String name = body != null && body.hasNonNull("name") ? body.get("name").asText().trim() : "";
            String color = body != null && body.hasNonNull("color") ? body.get("color").asText().trim() : "#4f46e5";

            if (name.isEmpty() || name.length() > 50) {
                sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Tên thẻ phải từ 1–50 ký tự");
                return;
            }
            if (!color.matches("^#[0-9a-fA-F]{6}$")) color = "#4f46e5";

            var created = tagRepository.create(name, color);
            resp.setStatus(HttpServletResponse.SC_CREATED);
            objectMapper.writeValue(resp.getWriter(), created);
        } catch (SQLException e) {
            if (e.getErrorCode() == MYSQL_DUPLICATE_KEY) {
                sendError(resp, HttpServletResponse.SC_CONFLICT, "Tên thẻ đã tồn tại");
                return;
            }
            logger.error("Tag POST failed", e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi tạo thẻ");
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        if (!"/assign".equals(path)) {
            sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Endpoint không tồn tại");
            return;
        }
        try {
            JsonNode body = objectMapper.readTree(req.getInputStream());
            if (body == null || !body.hasNonNull("code")) {
                sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu mã rút gọn");
                return;
            }
            String code = body.get("code").asText().trim();
            List<Long> tagIds = new ArrayList<>();
            if (body.has("tagIds") && body.get("tagIds").isArray()) {
                body.get("tagIds").forEach(n -> { if (n.canConvertToLong()) tagIds.add(n.asLong()); });
            }
            boolean ok = tagRepository.replaceTagsForUrl(code, tagIds);
            if (!ok) {
                sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy liên kết");
                return;
            }
            objectMapper.writeValue(resp.getWriter(), Map.of("status", "ok", "code", code));
        } catch (SQLException e) {
            logger.error("Tag assign failed", e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi gán thẻ cho liên kết");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String idRaw = req.getParameter("id");
        if (idRaw == null || idRaw.isBlank()) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "Thiếu tham số id");
            return;
        }
        try {
            long id = Long.parseLong(idRaw.trim());
            if (!tagRepository.delete(id)) {
                sendError(resp, HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy thẻ");
                return;
            }
            objectMapper.writeValue(resp.getWriter(), Map.of("status", "deleted", "id", id));
        } catch (NumberFormatException e) {
            sendError(resp, HttpServletResponse.SC_BAD_REQUEST, "id không hợp lệ");
        } catch (SQLException e) {
            logger.error("Tag DELETE failed", e);
            sendError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Lỗi xóa thẻ");
        }
    }

    private void sendError(HttpServletResponse resp, int status, String message) throws IOException {
        resp.setStatus(status);
        objectMapper.writeValue(resp.getWriter(), Map.of("error", message));
    }
}