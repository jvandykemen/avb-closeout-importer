# AVB Closeout Importer

Web app that imports `.xlsx` spreadsheets into the `avb_closeout` MySQL table. Built for the AVB junior developer coding challenge.

Primary implementation is Java/Spring Boot. Included a Python/Flask version for the bonus.

## Run with Docker

```
docker compose up --build
```

App runs at http://localhost:8080. MySQL is on port 3306.

For the Python version:
```
docker compose --profile python up
```
Runs at http://localhost:5000.

## Run without Docker

### Java
Requires JDK 17 and Maven 3.9+.

```
cd java
mvn spring-boot:run
```

DB config via env vars (defaults in `application.yml`):
- `DB_URL` (e.g. `jdbc:mysql://localhost:3306/avb`)
- `DB_USERNAME`
- `DB_PASSWORD`

Or build a jar:
```
mvn clean package
java -jar target/closeout-importer.jar
```

### Python
Requires Python 3.11+.

```
cd python
pip install -r requirements.txt
python app.py
```

Env vars: `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`.

## Tests

```
cd java
mvn test
```

Parser tests use in-memory workbooks built with POI, no fixture files needed.

## Notes on the implementation

A few things the spec called out that aren't obvious from the code:

- **Header row detection.** Headers don't have to be in row 1. The parser scans the first 25 rows of each sheet and picks the first row containing all six required column names (after lowercasing and whitespace normalization).
- **Merged header cells.** When a header spans merged cells, POI only returns a value for the anchor cell. The parser resolves this by checking `sheet.getMergedRegions()` for any empty cell.
- **Lenient `linq_id`.** Strips commas ("1,234" works) and handles the "1234.0" string POI returns for numeric cells.
- **Upsert.** Uses `INSERT ... ON DUPLICATE KEY UPDATE` so re-importing a file updates existing rows instead of erroring.
- **Multi-sheet.** Every sheet is processed. Sheets without the required headers are skipped with a reason shown in the UI.
- **Error reporting.** Row numbers are 1-indexed to match what Excel shows the user, not POI's 0-indexed rows.

## Bonus items

- Docker Compose stack with MySQL 5.7
- Python/Flask implementation (~250 LOC vs ~800 for Java)
- AI prompts documented in `PROMPTS.md`

## Project structure

```
java/                   Spring Boot app
  src/main/java/com/avb/closeout/
    controller/         HTTP handlers
    service/            Parser + import orchestration
    repository/         JdbcTemplate upsert
    model/              Data classes
  src/test/             Parser tests

python/                 Flask app (single file + templates)

db/init.sql             Schema + seed data
docker-compose.yml
```
