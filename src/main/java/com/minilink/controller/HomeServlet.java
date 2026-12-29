package com.minilink.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet({"/home", "/dashboard"})
public class HomeServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        String view = "/dashboard".equals(path)
                ? "/WEB-INF/views/dashboard.jsp"
                : "/WEB-INF/views/home.jsp";
        req.getRequestDispatcher(view).forward(req, resp);
    }
}