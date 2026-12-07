package edu.uga.watchlist;

import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
class FilmController {
    private static final int PAGE_SIZE = 12;
    private final FilmDatabase db;
    private final FilmFinder finder;
    FilmController(FilmDatabase db, FilmFinder finder) {
        this.db = db;
        this.finder = finder;
    }

    @GetMapping("/")
    String discover(@RequestParam(defaultValue="") String q, @RequestParam(defaultValue="0") int genre,
                    @RequestParam(defaultValue="0") int minutes, @RequestParam(defaultValue="1") int page, Model model) {
        validatePage(page);
        if (q.length() > 160 || genre < 0 || minutes < 0 || minutes > 999) throw badRequest();
        var genres = db.rows("genres");
        genres.forEach(g -> g.put("selected", ((Number) g.get("genre_id")).intValue() == genre));
        String title = q.strip();
        var films = db.rows("catalog", title, minutes, minutes, genre, genre, PAGE_SIZE + 1, (long)(page - 1) * PAGE_SIZE);
        var base = UriComponentsBuilder.fromPath("/").queryParam("q", title).queryParam("genre", genre).queryParam("minutes", minutes);
        model.addAttribute("films", slice(films, page, base, model));
        model.addAttribute("genresList", genres);
        model.addAttribute("q", title);
        model.addAttribute("minutes", minutes == 0 ? "" : minutes);
        model.addAttribute("filtered", !title.isEmpty() || genre > 0 || minutes > 0);
        if (page == 1 && title.isEmpty() && genre == 0 && minutes == 0) {
            var featured = db.first("details", 3022);
            if (!featured.isEmpty()) model.addAttribute("featured", featured);
        }
        model.addAttribute("finderEnabled", finder.enabled());
        return page(model, "discover", "Discover");
    }

    @PostMapping("/discover/assist")
    String assisted(@RequestParam String request, RedirectAttributes flash) {
        try {
            var filters = finder.interpret(request, db.rows("genres"));
            flash.addAttribute("q", filters.title());
            flash.addAttribute("genre", filters.genre());
            flash.addAttribute("minutes", filters.minutes());
            flash.addFlashAttribute("notice", "The catalog is showing your suggested filters.");
        } catch (FilmFinder.Unavailable ex) {
            flash.addFlashAttribute("notice", ex.getMessage());
        }
        return "redirect:/";
    }

    @GetMapping("/films/{id}")
    String film(@PathVariable int id, HttpSession session, Model model) {
        var film = db.first("details", id);
        if (film.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        model.addAttribute("film", film);
        model.addAttribute("reviews", db.rows("filmReviews", id));
        var similar = db.rows("similar", id);
        model.addAttribute("hasSimilar", !similar.isEmpty());
        model.addAttribute("similar", similar);
        Object member = session.getAttribute("memberId");
        Map<String,Object> mine = member == null ? Map.of() : db.first("myReview", member, id);
        var draft = model.asMap();
        var stars = new ArrayList<Map<String,Object>>();
        Object selected = draft.getOrDefault("draftStars", mine.getOrDefault("stars", 0));
        for (int i = 1; i <= 5; i++) stars.add(Map.of("value", i, "selected", Objects.equals(String.valueOf(selected), String.valueOf(i))));
        model.addAttribute("starsList", stars);
        model.addAttribute("reviewText", draft.getOrDefault("draftBody", mine.getOrDefault("body","")));
        model.addAttribute("hasReview", !mine.isEmpty());
        model.addAttribute("saved", member != null && !db.first("watchState", member, id).isEmpty());
        return page(model, "film", (String) film.get("title"));
    }

    @GetMapping("/watchlist")
    String watchlist(HttpSession session, Model model) {
        var entries = db.rows("watchlist", session.getAttribute("memberId"));
        for (var row : entries) row.put("watched", "Watched".equals(row.get("watch_status")));
        model.addAttribute("entries", entries);
        model.addAttribute("count", entries.size());
        return page(model, "watchlist", "Watchlist");
    }

    @PostMapping("/films/{id}/save")
    String save(@PathVariable int id, HttpSession session, RedirectAttributes flash) {
        requireFilm(id);
        try {
            db.change("saveFilm", session.getAttribute("memberId"), id);
        } catch (DuplicateKeyException ignored) {
            // Repeated submissions leave the original status and save date intact.
        }
        flash.addFlashAttribute("notice", "Saved to your watchlist.");
        return "redirect:/films/" + id;
    }

    @PostMapping("/watchlist/{id}/status")
    String status(@PathVariable int id, @RequestParam String status, HttpSession session) {
        if (!List.of("Watched", "Planned").contains(status)) throw badRequest();
        db.change("setStatus", status, session.getAttribute("memberId"), id);
        return "redirect:/watchlist";
    }

    @PostMapping("/watchlist/{id}/remove")
    String removeFilm(@PathVariable int id, HttpSession session, RedirectAttributes flash) {
        db.change("removeFilm", session.getAttribute("memberId"), id);
        flash.addFlashAttribute("notice", "Watchlist updated.");
        return "redirect:/watchlist";
    }

    @GetMapping("/reviews")
    String journal(HttpSession session, Model model) {
        var reviews = db.rows("myReviews", session.getAttribute("memberId"));
        model.addAttribute("entries", reviews);
        model.addAttribute("count", reviews.size());
        return page(model, "journal", "My reviews");
    }

    @GetMapping("/community")
    String community(@RequestParam(defaultValue="1") int page, Model model) {
        validatePage(page);
        var rows = db.rows("community", PAGE_SIZE + 1, (long)(page - 1) * PAGE_SIZE);
        model.addAttribute("entries", slice(rows, page, UriComponentsBuilder.fromPath("/community"), model));
        return page(model, "community", "Community");
    }

    @PostMapping("/films/{id}/review/{action:create|edit}")
    String review(@PathVariable int id, @PathVariable String action, @RequestParam int stars,
                  @RequestParam String body, HttpSession session, RedirectAttributes flash) {
        String text = body.strip();
        if (stars < 1 || stars > 5 || text.isEmpty() || text.codePointCount(0, text.length()) > 1000) {
            flash.addFlashAttribute("notice", "Choose 1–5 stars and enter a review of 1–1,000 characters.");
            flash.addFlashAttribute("draftBody", body);
            flash.addFlashAttribute("draftStars", stars);
            return "redirect:/films/" + id + "#review";
        }
        requireFilm(id);
        Object member = session.getAttribute("memberId");
        String message = "Review saved.";
        if (action.equals("create")) {
            try {
                db.change("createReview", member, id, stars, text);
            } catch (DuplicateKeyException ex) {
                message = "You already reviewed this film. Use the editor to update it.";
            }
        } else if (db.change("editReview", stars, text, member, id) == 0) {
            message = "This review was removed. Publish it again to add it to your journal.";
            flash.addFlashAttribute("draftBody", text);
            flash.addFlashAttribute("draftStars", stars);
        }
        flash.addFlashAttribute("notice", message);
        return "redirect:/films/" + id + "#review";
    }

    @PostMapping("/films/{id}/review/delete")
    String deleteReview(@PathVariable int id, HttpSession session, RedirectAttributes flash) {
        db.change("removeReview", session.getAttribute("memberId"), id);
        flash.addFlashAttribute("notice", "Your journal has been updated.");
        return "redirect:/reviews";
    }

    private void requireFilm(int id) {
        if (db.first("details", id).isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static String page(Model model, String template, String title) {
        model.addAttribute("pageTitle", title);
        model.addAttribute(template + "Active", true);
        return template;
    }

    private static void validatePage(int page) {
        if (page < 1) throw badRequest();
    }

    private static ResponseStatusException badRequest() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }

    private static List<Map<String,Object>> slice(List<Map<String,Object>> rows, int page,
            UriComponentsBuilder base, Model model) {
        if (page > 1) model.addAttribute("previous", base.replaceQueryParam("page", page - 1).build().encode().toUriString());
        if (rows.size() > PAGE_SIZE) model.addAttribute("nextPage", base.replaceQueryParam("page", page + 1).build().encode().toUriString());
        model.addAttribute("pageNo", page);
        return rows.subList(0, Math.min(rows.size(), PAGE_SIZE));
    }
}
