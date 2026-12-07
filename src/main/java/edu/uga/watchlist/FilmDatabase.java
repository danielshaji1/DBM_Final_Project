package edu.uga.watchlist;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class FilmDatabase {
    private final JdbcTemplate jdbc;
    private final Map<String, String> queries = new HashMap<>();

    FilmDatabase(JdbcTemplate jdbc) throws IOException {
        this.jdbc = jdbc;
        // The submission catalog is packaged into the jar, so documentation and runtime SQL agree.
        var resource = new ClassPathResource("queries.sql");
        try (var reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String name = null;
            var sql = new StringBuilder();
            for (String line; (line = reader.readLine()) != null;) {
                String trimmed = line.strip();
                if (trimmed.startsWith("-- name: ")) {
                    name = trimmed.substring(9);
                } else if (!trimmed.isEmpty() && !trimmed.startsWith("--")) {
                    sql.append(line).append('\n');
                    if (trimmed.endsWith(";")) {
                        String statement = sql.toString().stripTrailing();
                        if (name == null || queries.put(name, statement.substring(0, statement.length() - 1)) != null) {
                            throw new IOException("Missing or duplicate SQL statement name");
                        }
                        name = null;
                        sql.setLength(0);
                    }
                }
            }
            if (name != null || !sql.isEmpty()) throw new IOException("Unterminated SQL statement");
        }
    }

    List<Map<String, Object>> rows(String name, Object... parameters) {
        return jdbc.queryForList(queries.get(name), parameters);
    }

    Map<String, Object> first(String name, Object... parameters) {
        return rows(name, parameters).stream().findFirst().orElse(Map.of());
    }

    int change(String name, Object... parameters) {
        return jdbc.update(queries.get(name), parameters);
    }
}
