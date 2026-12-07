Movie Watchlist and Review Tracker
CSCI 4370 | Spring Boot and MySQL term project

Open http://127.0.0.1:8080/ to browse the catalog. The application lets film
viewers keep a private watchlist, record what they watched, write and revise
reviews, and discover other films through shared MovieLens rating patterns.

Individual contributions
Daniel supplied the final-project brief and identified the Kaggle MovieLens
dataset. The following are proposed credits based on the team's Project 2
roles. Each member should confirm or correct their entry before submission.

Daniel Shaji — Film scores and review counts. Verify that MovieLens ratings
and local community reviews produce independent averages and counts.
Lucas Patsy — Demo data. Check the seeded accounts, watchlists and written
reviews and verify the row counts after a fresh import.
Dhaval Pucha — Personal watchlist. Verify saving a film, changing its viewing
status, removing it and keeping each member's list private.
Brendan Sheppard — Relational design and timestamps. Review the composite
keys, functional dependencies and ordering of saved films and recent reviews.
Iliya Shapirov — Catalog filters and authentication. Verify genre and title
search, registration, login, and returning to the selected film after sign-in.

Run on Daniel's Mac (already populated)
Open http://127.0.0.1:8080/ if the server is running. To restart after a reboot,
open Docker Desktop and wait until its engine is ready. Then open Terminal:

  cd "$HOME/dbm_final_proj/DBM_Final_Project"
  docker start mysql-server-x370
  java -jar target/movie-watchlist-1.0.0.jar

Keep Terminal open while using the app. Press Ctrl+C there to stop the Java
server. The course container stores this Mac's accounts, reviews and watchlists.

Run on a new Windows PC or Mac
1. For a GitHub checkout, clone the repository and run mvn clean package
   in its root with Maven and a JDK installed to create the runnable JAR.
   Alternatively, copy Movie-Watchlist-and-Review-Tracker.zip to the other computer. Extract
   it into a local folder. Open the extracted folder that contains pom.xml,
   compose.yaml and readme.txt in Windows PowerShell or macOS Terminal.
2. Install a JDK (17 or 21) and Docker Desktop. Start Docker Desktop and wait
   for the engine. On Windows use Linux containers (the WSL 2 backend works).
   Check the tools in the same terminal:

     java -version
     docker compose version

3. If this is a new setup with port 33306 available, run:

     docker compose up -d --wait

   Compose starts only MySQL, runs ddl.sql then data.sql on first launch, and
   waits for the database. The first run downloads the image. The named volume
   preserves local changes. Continue to use the same extracted folder.
4. Run the prebuilt Java application included in the ZIP:

     java -jar target/movie-watchlist-1.0.0.jar

5. Open http://127.0.0.1:8080/ in a browser on that computer. Sign in as iris
   with IrisScreen27! or use one of the other accounts below. Each installation
   starts with the demo dataset and keeps its own subsequent changes.
6. To stop, press Ctrl+C in the Java terminal and run docker compose stop.
   To reopen, repeat steps 3 and 4. If the database fails to start, run
   docker compose logs db. Use docker compose ps to check its status.

Build from source for the class demonstration or after an edit
Install Maven 3.6.3 or newer and use a JDK. Run these from the folder containing
pom.xml with the database running. These commands work in Terminal or PowerShell:

  mvn clean package
  java -jar target/movie-watchlist-1.0.0.jar

Use the existing course database on another computer
If mysql-server-x370 already uses port 33306, use that container in place of
step 3. Run docker start mysql-server-x370. For an existing populated tracker
database, continue at step 4. For a course container that has never hosted
this tracker, run the following once from the extracted project folder:

  docker cp ddl.sql mysql-server-x370:/tmp/movie_ddl.sql
  docker cp data.sql mysql-server-x370:/tmp/movie_data.sql
  docker exec -it mysql-server-x370 mysql --default-character-set=utf8mb4 -u root -p

Enter the course container's administrator password. At the mysql prompt run:

  SOURCE /tmp/movie_ddl.sql;
  SOURCE /tmp/movie_data.sql;
  USE move_watchlist;
  SELECT COUNT(*) AS films FROM film;
  SELECT COUNT(*) AS archive_ratings FROM lens_rating;
  SELECT COUNT(*) AS local_reviews FROM review;
  exit

The initial counts are 9,742 films, 100,836 archive ratings and 1,200 written
reviews. The physical schema and database login keep the names used on Daniel's
Mac so the renamed application opens existing accounts and viewing history.

Local JDBC configuration
  Database      move_watchlist
  JDBC URL      jdbc:mysql://127.0.0.1:33306/move_watchlist?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true
  Username      move_app
  Password      MoveLocalDemo2026!

The runtime account is created by ddl.sql with table-specific privileges.
Override SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME and
SPRING_DATASOURCE_PASSWORD for a separately provisioned MySQL installation.

Three seeded application logins
  Username       Password
  iris           IrisScreen27!
  marlo          MarloReel48!
  theo           TheoFrame36!

Pages and data
  /              Search the complete MovieLens catalog by title or genre.
                 A maximum runtime restricts matches to the 14 films with
                 a documented edition length. Featured records appear first.
  /films/3022    Example detail page for The General. View credits, historical
                 and local scores, latest reviews and recommendations. Signed-in
                 members can save the film and create, edit or delete a review.
  /watchlist     View your saved films, mark them watched/planned or remove them.
  /reviews       Read your own reviews and return to their editors.
  /community     Browse public reviews newest first, 12 per page.
  /signup        Register an account. New accounts start with empty personal lists.
  /login         Sign in. The selected film or private page can be resumed.

The historical MovieLens score uses half-star ratings from the 2018 dataset.
The community score uses whole-star reviews written by local accounts.
"Also liked" selects other films rated 4+ by at least three MovieLens viewers
who rated the open film 4+. Candidates are ranked by (sum of the qualifying
scores + 15) / (qualifying vote count + 5). This shrinks small samples toward
3 stars. Ties use shared viewer count and film ID. Sparse titles can have fewer
than three suggestions. All recommendation data and computation are local.

Optional Gemini natural-language search
Set GEMINI_API_KEY in the server environment before starting the app. Set
GEMINI_MODEL to a generateContent-compatible model available to that key
(default gemini-3.5-flash-lite). Sign in, open Discover and expand "Search in
your own words." Example: "Find comedies under 80 minutes." Only the search
request and the allowed genre labels/IDs go to Google. The server validates
the returned title fragment, genre ID and runtime and applies the catalog's
prepared query. Provider errors leave the manual filters available. The
complete catalog, recommendations, watchlist and journal work without a key.

Technologies
Java 17 target, Maven, Spring Boot 3.5.6, Spring MVC, Spring JDBC/JdbcTemplate,
MySQL Connector/J, MySQL 8.1.0/InnoDB on Docker, Spring Security Crypto/BCrypt,
JMustache templates, HTML and CSS. The server uses Java HttpClient and Jackson
for optional Gemini REST calls. Spring Boot provides HikariCP connection
pooling, embedded Tomcat and SLF4J/Logback. The full resolved dependency tree
with versions is available with mvn dependency:tree.
Offline preparation and checks used Python (CSV, random, bcrypt, Requests,
Beautiful Soup, Pillow, ReportLab, PyMySQL and Playwright), Poppler and Chrome.
The SQL snapshot, images and PDF reports are bundled. Starting the app only
requires the Java/Maven and database setup above.

Submission files
  prelim.pdf       Proposal, features, interfaces, technology and data plan
  db_design.pdf    Relations, keys, dependencies and normalization through BCNF
  ddl.sql          Ten base tables, integrity constraints, indexes and grants
  data.sql         Transactional UTF-8 SQL seed snapshot
  datasource.txt   Kaggle and GroupLens provenance, film artwork and demo generation
  queries.sql      All 18 named, page-linked application statements; loaded by the app
  perf.txt         Two measured index comparisons and actual MySQL execution plans
  security.txt     Password storage, sessions and database access
  pom.xml, src/    Build definition, Java sources, templates and bundled artwork
  compose.yaml     MySQL-only setup for a new Windows or Mac installation
