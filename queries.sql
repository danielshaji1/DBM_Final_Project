-- This is the runtime catalog. Each block is executed as a JDBC prepared statement.
-- name: catalog
-- / — Browse films by literal title fragment, exact genre (0 means all) and maximum runtime.
SELECT f.film_id, f.title, f.release_year, p.minutes, p.film_id AS artwork,
       (SELECT ROUND(AVG(l.rating), 1) FROM lens_rating l WHERE l.film_id = f.film_id) AS score,
       (SELECT GROUP_CONCAT(g.label ORDER BY g.label SEPARATOR ' · ')
        FROM film_genre fg JOIN genre g ON g.genre_id = fg.genre_id
        WHERE fg.film_id = f.film_id) AS genres
FROM film f LEFT JOIN program_note p ON p.film_id = f.film_id
WHERE LOCATE(?, f.title) > 0 AND (? = 0 OR p.minutes <= ?)
  AND (? = 0 OR EXISTS (SELECT 1 FROM film_genre fg WHERE fg.film_id = f.film_id AND fg.genre_id = ?))
ORDER BY (p.film_id IS NULL), f.title, f.film_id LIMIT ? OFFSET ?;

-- name: genres
-- / — Supply the genre selector and the allowed genre choices for assisted searches.
SELECT genre_id, label FROM genre ORDER BY label;

-- name: details
-- / and /films/{id} — Load the editorial selection or film detail with credits and an up-to-date score.
SELECT f.film_id, f.title, f.release_year, p.minutes, p.synopsis, p.film_id AS artwork,
       (SELECT ROUND(AVG(l.rating), 1) FROM lens_rating l WHERE l.film_id = f.film_id) AS lens_score,
       (SELECT COUNT(*) FROM lens_rating l WHERE l.film_id = f.film_id) AS lens_votes,
       (SELECT GROUP_CONCAT(g.label ORDER BY g.label SEPARATOR ' · ') FROM film_genre fg
        JOIN genre g ON g.genre_id = fg.genre_id WHERE fg.film_id = f.film_id) AS genres,
       (SELECT GROUP_CONCAT(d.credit_name ORDER BY d.credit_name SEPARATOR ', ') FROM film_director fd
        JOIN director d ON d.director_id = fd.director_id WHERE fd.film_id = f.film_id) AS directors,
       COALESCE(CAST(ROUND(AVG(r.stars), 1) AS CHAR), '—') AS score, COUNT(r.stars) AS votes
FROM film f LEFT JOIN program_note p ON p.film_id = f.film_id LEFT JOIN review r ON r.film_id = f.film_id
WHERE f.film_id = ? GROUP BY f.film_id, p.film_id;

-- name: filmReviews
-- /films/{id} — Show the 12 latest viewer reviews of one title, including the author.
SELECT a.username, r.stars, r.body, DATE_FORMAT(r.updated_at, '%b %e, %Y') AS reviewed
FROM (SELECT member_id, stars, body, updated_at FROM review WHERE film_id = ?
      ORDER BY updated_at DESC, member_id DESC LIMIT 12) r
JOIN account a ON a.member_id = r.member_id
ORDER BY r.updated_at DESC, r.member_id DESC;

-- name: community
-- /community — Page through the newest reviews and identify each reviewer and film.
SELECT r.film_id, f.title, a.username, r.stars, r.body, DATE_FORMAT(r.updated_at, '%b %e, %Y') AS reviewed
FROM (SELECT film_id, member_id, stars, body, updated_at FROM review
      ORDER BY updated_at DESC, member_id DESC, film_id DESC LIMIT ? OFFSET ?) r
JOIN film f ON f.film_id = r.film_id JOIN account a ON a.member_id = r.member_id
ORDER BY r.updated_at DESC, r.member_id DESC, r.film_id DESC;

-- name: myReviews
-- /reviews — Show the signed-in member's journal with film links and personal ratings.
SELECT f.film_id, f.title, r.stars, r.body, DATE_FORMAT(r.updated_at, '%b %e, %Y') AS reviewed
FROM review r JOIN film f ON f.film_id = r.film_id WHERE r.member_id = ?
ORDER BY r.updated_at DESC, f.film_id DESC;

-- name: myReview
-- /films/{id} — Prefill the signed-in viewer's review editor.
SELECT stars, body FROM review WHERE member_id = ? AND film_id = ?;

-- name: createReview
-- /films/{id} — Publish the member's first review of the film.
INSERT INTO review (member_id, film_id, stars, body) VALUES (?, ?, ?, ?);

-- name: editReview
-- /films/{id} — Update the signed-in author's rating, text, and edit time.
UPDATE review SET stars = ?, body = ?, updated_at = CURRENT_TIMESTAMP(6) WHERE member_id = ? AND film_id = ?;

-- name: removeReview
-- /films/{id} — Delete a review owned by the viewer.
DELETE FROM review WHERE member_id = ? AND film_id = ?;

-- name: watchlist
-- /watchlist — Display the viewer's saved titles with status, runtime and year.
SELECT f.film_id, f.title, p.minutes, p.film_id AS artwork, f.release_year, w.watch_status,
       DATE_FORMAT(w.added_at, '%b %e, %Y') AS added
FROM watch_entry w JOIN film f ON f.film_id = w.film_id LEFT JOIN program_note p ON p.film_id = f.film_id WHERE w.member_id = ?
ORDER BY w.added_at DESC, f.film_id;

-- name: watchState
-- /films/{id} — Determine whether this viewer has already saved the film.
SELECT watch_status FROM watch_entry WHERE member_id = ? AND film_id = ?;

-- name: saveFilm
-- /films/{id} — Add the film to the viewer's personal watchlist.
INSERT INTO watch_entry (member_id, film_id) VALUES (?, ?);

-- name: setStatus
-- /watchlist — Change a saved film between planned and watched.
UPDATE watch_entry SET watch_status = ? WHERE member_id = ? AND film_id = ?;

-- name: removeFilm
-- /watchlist — Remove a saved film from this member's list.
DELETE FROM watch_entry WHERE member_id = ? AND film_id = ?;

-- name: newAccount
-- /signup — Register a unique username and its salted password hash.
INSERT INTO account (username, password_hash) VALUES (?, ?);

-- name: credentials
-- /login and /signup — Look up a member for password verification or a new session.
SELECT member_id, username, password_hash FROM account WHERE username = ?;

-- name: similar
-- /films/{id} — Recommend films with positive votes from at least three viewers who liked this title.
SELECT f.film_id, f.title, picks.shared
FROM (SELECT other.film_id, COUNT(*) AS shared,
             (SUM(other.rating) + 5 * 3.0) / (COUNT(*) + 5) AS weighted_score
      FROM lens_rating anchor JOIN lens_rating other ON other.viewer_no = anchor.viewer_no
      WHERE anchor.film_id = ? AND anchor.rating >= 4 AND other.film_id <> anchor.film_id
        AND other.rating >= 4
      GROUP BY other.film_id HAVING COUNT(*) >= 3
      ORDER BY weighted_score DESC, shared DESC, other.film_id LIMIT 3) picks
JOIN film f ON f.film_id = picks.film_id
ORDER BY picks.weighted_score DESC, picks.shared DESC, f.film_id;
