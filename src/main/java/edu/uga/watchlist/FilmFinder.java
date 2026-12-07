package edu.uga.watchlist;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class FilmFinder {
    record Filters(String title, int genre, int minutes) {}
    static class Unavailable extends Exception {
        Unavailable(String message) { super(message); }
    }
    private final ObjectMapper json;
    private final String key;
    private final URI endpoint;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

    FilmFinder(ObjectMapper json, @Value("${GEMINI_API_KEY:}") String key,
               @Value("${GEMINI_MODEL:gemini-3.5-flash-lite}") String model) {
        this.json = json;
        this.key = key;
        if (!model.matches("[a-zA-Z0-9._-]+")) throw new IllegalArgumentException("Invalid Gemini model name");
        endpoint = URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");
    }

    boolean enabled() { return !key.isBlank(); }

    Filters interpret(String request, List<Map<String,Object>> genres) throws Unavailable {
        if (!enabled()) throw new Unavailable("AI search is unavailable. Use the catalog filters.");
        if (request.isBlank() || request.length() > 300) throw new Unavailable("Enter a search of 1–300 characters.");
        String instruction = "Extract catalog filters from the viewer request. Return one JSON object with "
                + "title (string, empty unless a film title was named), genre (integer genre_id, zero for any), "
                + "minutes (integer maximum runtime inclusive, zero for any). For under an integer number "
                + "of minutes subtract one. Only use these genre IDs: " + genres;
        try {
            var payload = Map.of("systemInstruction", Map.of("parts", List.of(Map.of("text", instruction))),
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", request)))),
                    "generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0));
            var call = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(12))
                    .header("x-goog-api-key", key).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
            var response = client.send(call, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                JsonNode parts = json.readTree(response.body()).path("candidates").path(0).path("content").path("parts");
                for (JsonNode part : parts) {
                    if (part.path("thought").asBoolean() || !part.has("text")) continue;
                    JsonNode value = json.readTree(part.path("text").asText());
                    if (value == null || !value.path("title").isTextual() || !value.path("genre").canConvertToInt()
                            || !value.path("genre").isIntegralNumber() || !value.path("minutes").isIntegralNumber()
                            || !value.path("minutes").canConvertToInt()) continue;
                    var result = new Filters(value.get("title").asText().strip(), value.get("genre").intValue(), value.get("minutes").intValue());
                    boolean validGenre = result.genre() == 0 || genres.stream()
                            .anyMatch(g -> ((Number) g.get("genre_id")).intValue() == result.genre());
                    if (validGenre && result.title().length() <= 160 && result.minutes() >= 0 && result.minutes() <= 999) return result;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (java.io.IOException ignored) {
            // No search text, API key, or provider response belongs in an error page.
        }
        throw new Unavailable("AI search could not build these filters. Try the title, genre, and runtime fields.");
    }
}
