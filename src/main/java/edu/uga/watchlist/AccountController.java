package edu.uga.watchlist;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
class AccountController {
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);
    private final String dummyHash = bcrypt.encode("timing-padding-for-unknown-names");
    private final FilmDatabase db;
    AccountController(FilmDatabase db) { this.db = db; }

    private String destination(String path) {
        return path.matches("/(watchlist|reviews|films/[0-9]+)?") ? path : "/";
    }

    @GetMapping({"/login", "/signup"})
    String form(HttpServletRequest req, @RequestParam(defaultValue="/") String next, Model model) {
        boolean signup = req.getServletPath().equals("/signup");
        model.addAttribute("signup", signup);
        model.addAttribute("pageTitle", signup ? "Create an account" : "Sign in");
        model.addAttribute("next", destination(next));
        return "account";
    }

    @PostMapping({"/login", "/signup"})
    String submit(HttpServletRequest req, @RequestParam String username, @RequestParam String password,
                  @RequestParam(defaultValue="/") String next, Model model) {
        boolean signup = req.getServletPath().equals("/signup");
        String name = username.strip();
        boolean fits = password.getBytes(StandardCharsets.UTF_8).length <= 72 && password.indexOf('\0') < 0;
        String error = "That username and password did not match.";
        Map<String,Object> account = Map.of();
        if (signup) {
            if (!name.matches("[A-Za-z0-9_]{3,32}") || !fits || password.length() < 10) {
                error = "Use 3–32 letters, digits or underscores for your username and a password of at least 10 characters, up to 72 UTF-8 bytes.";
            } else {
                try {
                    db.change("newAccount", name, bcrypt.encode(password));
                    account = db.first("credentials", name);
                } catch (DuplicateKeyException ex) {
                    error = "That username is already in use.";
                }
            }
        } else if (fits && name.length() <= 32) {
            var candidate = db.first("credentials", name);
            String hash = candidate.isEmpty() ? dummyHash : (String) candidate.get("password_hash");
            if (bcrypt.matches(password, hash)) account = candidate;
        }
        if (!account.isEmpty()) {
            req.changeSessionId();
            HttpSession session = req.getSession();
            session.setAttribute("memberId", ((Number) account.get("member_id")).longValue());
            session.setAttribute("username", account.get("username"));
            session.setAttribute("csrf", java.util.UUID.randomUUID().toString());
            return "redirect:" + destination(next);
        }
        model.addAttribute("error", error);
        model.addAttribute("enteredName", name);
        return form(req, next, model);
    }

    @PostMapping("/logout")
    String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/";
    }
}
