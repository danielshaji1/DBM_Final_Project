-- Install once on the class MySQL server (8.0.16+). No existing database is dropped.
CREATE DATABASE move_watchlist CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE move_watchlist;

CREATE TABLE account (
    member_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(32) NOT NULL UNIQUE,
    password_hash CHAR(60) CHARACTER SET ascii NOT NULL
) ENGINE=InnoDB;

CREATE TABLE film (
    film_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    release_year SMALLINT UNSIGNED CHECK (release_year BETWEEN 1880 AND 9999)
) ENGINE=InnoDB;

CREATE TABLE program_note (
    film_id INT UNSIGNED PRIMARY KEY,
    minutes SMALLINT UNSIGNED NOT NULL CHECK (minutes > 0),
    synopsis VARCHAR(650) NOT NULL,
    FOREIGN KEY (film_id) REFERENCES film(film_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE lens_rating (
    viewer_no SMALLINT UNSIGNED NOT NULL,
    film_id INT UNSIGNED NOT NULL,
    rating DECIMAL(2,1) NOT NULL CHECK (rating BETWEEN 0.5 AND 5 AND MOD(rating, 0.5) = 0),
    rated_epoch INT UNSIGNED NOT NULL,
    PRIMARY KEY (viewer_no, film_id),
    FOREIGN KEY (film_id) REFERENCES film(film_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE director (
    director_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    credit_name VARCHAR(100) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE genre (
    genre_id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    label VARCHAR(50) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE film_director (
    film_id INT UNSIGNED NOT NULL,
    director_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (film_id, director_id),
    FOREIGN KEY (film_id) REFERENCES film(film_id) ON DELETE CASCADE,
    FOREIGN KEY (director_id) REFERENCES director(director_id)
) ENGINE=InnoDB;

CREATE TABLE film_genre (
    film_id INT UNSIGNED NOT NULL,
    genre_id INT UNSIGNED NOT NULL,
    PRIMARY KEY (film_id, genre_id),
    FOREIGN KEY (film_id) REFERENCES film(film_id) ON DELETE CASCADE,
    FOREIGN KEY (genre_id) REFERENCES genre(genre_id)
) ENGINE=InnoDB;

CREATE TABLE watch_entry (
    member_id INT UNSIGNED NOT NULL,
    film_id INT UNSIGNED NOT NULL,
    watch_status ENUM('Planned','Watched') NOT NULL DEFAULT 'Planned',
    added_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (member_id, film_id),
    FOREIGN KEY (member_id) REFERENCES account(member_id) ON DELETE CASCADE,
    FOREIGN KEY (film_id) REFERENCES film(film_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE review (
    member_id INT UNSIGNED NOT NULL,
    film_id INT UNSIGNED NOT NULL,
    stars TINYINT UNSIGNED NOT NULL CHECK (stars BETWEEN 1 AND 5),
    body VARCHAR(1000) NOT NULL CHECK (CHAR_LENGTH(TRIM(body)) > 0),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (member_id, film_id),
    FOREIGN KEY (member_id) REFERENCES account(member_id) ON DELETE CASCADE,
    INDEX ix_review_film (film_id),
    FOREIGN KEY (film_id) REFERENCES film(film_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE INDEX ix_review_latest ON review (updated_at DESC, member_id DESC, film_id DESC);
CREATE INDEX ix_review_film_latest ON review (film_id, updated_at DESC, member_id DESC);

-- Dedicated local demonstration login. DDL requires a database administrator.
CREATE USER 'move_app'@'%' IDENTIFIED BY 'MoveLocalDemo2026!';
GRANT SELECT, INSERT ON move_watchlist.account TO 'move_app'@'%';
GRANT SELECT ON move_watchlist.film TO 'move_app'@'%';
GRANT SELECT ON move_watchlist.genre TO 'move_app'@'%';
GRANT SELECT ON move_watchlist.director TO 'move_app'@'%';
GRANT SELECT ON move_watchlist.film_director TO 'move_app'@'%';
GRANT SELECT ON move_watchlist.film_genre TO 'move_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON move_watchlist.watch_entry TO 'move_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON move_watchlist.review TO 'move_app'@'%';
GRANT SELECT ON move_watchlist.program_note TO 'move_app'@'%';
GRANT SELECT ON move_watchlist.lens_rating TO 'move_app'@'%';
