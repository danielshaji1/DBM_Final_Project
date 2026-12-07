package edu.uga.watchlist;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class WebSession extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        String path = req.getServletPath();
        if (path.startsWith("/art/") || path.equals("/site.css") || path.equals("/favicon.ico")) {
            chain.doFilter(req, res);
            return;
        }
        HttpSession session = req.getSession();
        if (session.getAttribute("csrf") == null) session.setAttribute("csrf", UUID.randomUUID().toString());
        res.setHeader("Cache-Control", "no-store");
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("Referrer-Policy", "same-origin");
        if ("POST".equals(req.getMethod())) {
            String submitted = req.getParameter("csrf");
            String expected = (String) session.getAttribute("csrf");
            if (submitted == null || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    submitted.getBytes(StandardCharsets.UTF_8))) {
                res.sendError(403, "Reload the page and try again.");
                return;
            }
        }
        boolean privatePage = path.equals("/watchlist") || path.equals("/reviews");
        boolean privateAction = "POST".equals(req.getMethod()) && !path.equals("/login") && !path.equals("/signup");
        if ((privatePage || privateAction) && session.getAttribute("memberId") == null) {
            res.sendRedirect("/login?next=" + (privatePage ? path : "/"));
            return;
        }
        chain.doFilter(req, res);
    }
}

@ControllerAdvice
class SessionModel {
    @ModelAttribute
    void addSession(HttpSession session, Model model) {
        model.addAttribute("csrf", session.getAttribute("csrf"));
        model.addAttribute("viewer", session.getAttribute("username"));
    }
}
