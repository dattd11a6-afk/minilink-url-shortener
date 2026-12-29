package com.minilink.controller;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageConfig;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.EnumMap;
import java.util.Map;

@WebServlet("/api/qr")
public class QrServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String code = req.getParameter("code");
        if (code == null || code.isBlank() || code.contains("/")) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã rút gọn không hợp lệ");
            return;
        }
        code = code.trim();

        int size = parseSize(req.getParameter("size"), 320);
        String fgHex = sanitizeHex(req.getParameter("fg"), "0f172a");
        String bgHex = sanitizeHex(req.getParameter("bg"), "ffffff");
        String format = "svg".equalsIgnoreCase(req.getParameter("format")) ? "svg" : "png";
        boolean download = "true".equalsIgnoreCase(req.getParameter("download"));

        String shortUrl = buildBaseUrl(req) + "/s/" + code;
        BitMatrix matrix;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 2);
            matrix = new QRCodeWriter().encode(shortUrl, BarcodeFormat.QR_CODE, size, size, hints);
        } catch (WriterException e) {
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Không thể tạo mã QR");
            return;
        }

        String safeFile = "minilink-qr-" + code.replaceAll("[^a-zA-Z0-9_-]", "");
        if ("svg".equals(format)) {
            resp.setContentType("image/svg+xml; charset=UTF-8");
            if (download) {
                resp.setHeader("Content-Disposition", "attachment; filename=\"" + safeFile + ".svg\"");
            }
            writeSvg(matrix, size, "#" + fgHex, "#" + bgHex, resp.getWriter());
        } else {
            resp.setContentType("image/png");
            if (download) {
                resp.setHeader("Content-Disposition", "attachment; filename=\"" + safeFile + ".png\"");
            }
            int onColor = 0xFF000000 | Integer.parseInt(fgHex, 16);
            int offColor = 0xFF000000 | Integer.parseInt(bgHex, 16);
            MatrixToImageConfig config = new MatrixToImageConfig(onColor, offColor);
            MatrixToImageWriter.writeToStream(matrix, "PNG", resp.getOutputStream(), config);
        }
    }

    private void writeSvg(BitMatrix matrix, int size, String fg, String bg, PrintWriter out) {
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        out.printf(
                "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %d %d\" width=\"%d\" height=\"%d\">",
                width, height, size, size
        );
        out.printf("<rect width=\"100%%\" height=\"100%%\" fill=\"%s\"/>", bg);
        out.printf("<path fill=\"%s\" d=\"", fg);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (matrix.get(x, y)) {
                    out.printf("M%d,%dh1v1h-1z", x, y);
                }
            }
        }
        out.print("\"/></svg>");
    }

    private String buildBaseUrl(HttpServletRequest req) {
        String scheme = req.getScheme();
        String host = req.getServerName();
        int port = req.getServerPort();
        String ctx = req.getContextPath();
        boolean defaultPort = ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
        return scheme + "://" + host + (defaultPort ? "" : ":" + port) + ctx;
    }

    private int parseSize(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            int val = Integer.parseInt(raw.trim());
            return Math.min(Math.max(val, 150), 800);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String sanitizeHex(String raw, String fallback) {
        if (raw == null) return fallback;
        String cleaned = raw.trim().replace("#", "");
        return cleaned.matches("^[0-9a-fA-F]{6}$") ? cleaned.toLowerCase() : fallback;
    }
}