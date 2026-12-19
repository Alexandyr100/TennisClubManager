# TennisClubManager: PostgreSQL, Database Scripts & Integration Tests

## Requirements

- **Java 21+**
- **Docker** (for `docker compose` and Testcontainers integration tests)
- **Maven Wrapper** (`./mvnw` in `backend/`)

---

## 1. Starting the Application

Start PostgreSQL 16 and the Spring Boot application with Docker Compose:

```bash
docker compose up --build
```

Then open [http://localhost:8080](http://localhost:8080). The Spring Boot application serves both the frontend pages and the REST API (under `/api`), so everything runs on one address.

Settings can be changed with environment variables or a `.env` file (see `.env.example`):

| Variable | Default |
|---|---|
| `POSTGRES_DB` | `tennis_club_db` |
| `POSTGRES_USER` | `postgres` |
| `POSTGRES_PASSWORD` | `postgres` |
| `DB_URL` | `jdbc:postgresql://localhost:5432/tennis_club_db` |
| `DB_USER` | `postgres` |
| `DB_PASSWORD` | `postgres` |
| `BREVO_API_KEY` | empty (emails stay queued) |
| `BREVO_SENDER_NAME` | `Тенис клуб` |
| `BREVO_SENDER_EMAIL` | `no-reply@tennisclub.local` |

### Demo Data

When the `postgres-db` container starts with an empty volume, PostgreSQL runs the scripts in `db/init/` in order:

- `01-schema.sql` creates the ENUM types, the tables and the indexes.
- `02-demo-data.sql` loads demo data for two clubs, ТК Хасково and ТК Ямбол, with their addresses and map coordinates.

Each club has an admin, two coaches and 37 players (40 accounts), plus more than 300 matches, group trainings, sign-ups and individual trainings. That is enough for the load check in the specification (20 users at once, up to 50 profiles and at least 100 training or match records per club). Dates are counted from the day the data is loaded, so there are always trainings in the coming days, and the Elo ratings are worked out from the completed matches.

All demo accounts use the password `Demo1234`.

| Role | Club | Email |
|---|---|---|
| Admin | ТК Хасково | `dimitar.stoyanov@example.com` |
| Coach | ТК Хасково | `georgi.nikolov@example.com` |
| Coach | ТК Хасково | `radoslav.angelov@example.com` |
| Player | ТК Хасково | `petar.ivanov@example.com`, `maria.todorova@example.com`, `stefan.kolev@example.com`, `elena.dimitrova@example.com`, `nikolay.petrov@example.com`, `viktoria.georgieva@example.com`, `ivan.hristov@example.com`, `desislava.marinova@example.com`, `aleksandar.tanev@example.com`, `gabriela.kirilova@example.com` |
| Admin | ТК Ямбол | `krasimir.vasilev@example.com` |
| Coach | ТК Ямбол | `ivanka.marinova@example.com` |
| Coach | ТК Ямбол | `valentin.krastev@example.com` |
| Player | ТК Ямбол | `todor.atanasov@example.com`, `daniela.hristova@example.com`, `boris.iliev@example.com`, `kalina.stefanova@example.com` |

The other players have addresses such as `martin.popov@example.com` and use the same password.

Good starting points for a demo:

- The ТК Хасково group training two days from now has 4 players in the main list and 3 reserves. One more player can join as the 4th reserve (for example `desislava.marinova@example.com`), and the player after that is refused (for example `aleksandar.tanev@example.com`). When a main player leaves, the first reserve moves up and both get an email.
- The match between Стефан Колев and Иван Христов is waiting for the admin to confirm the result.
- Players in ТК Ямбол cannot see anything from ТК Хасково, and the other way round.

The scripts run only when the volume is empty. To start again with fresh demo data (this deletes all data in the database):

```bash
docker compose down -v
docker compose up --build
```

### Running the Application Without Docker

With PostgreSQL 16 already running on `localhost:5432`, create the database and run the two scripts, then start the application:

```bash
createdb tennis_club_db
psql -d tennis_club_db -f db/init/01-schema.sql
psql -d tennis_club_db -f db/init/02-demo-data.sql
cd backend
./mvnw spring-boot:run
```

The pages are in `backend/src/main/resources/static/` and are packaged with the application, so restart it after changing them. To serve them straight from the folder while working on them, add `-Dspring-boot.run.arguments=--spring.web.resources.static-locations=file:src/main/resources/static/`.

### Email Notifications

Emails are sent through the Brevo API. Each event (training sign-ups, cancellations, reserve promotions, schedule changes, match updates) is first saved in the `email_notifications` table and then sent by a background job every 10 seconds, so a slow or unavailable email service never blocks the user.

- Without `BREVO_API_KEY`, notifications stay `pending` and are sent once a key is set.
- A failed send is tried again on the next run, 10 seconds later. After 3 failed attempts the notification is marked `failed`.
- Sent notifications are deleted after 30 days.

The demo accounts use `@example.com` addresses, which cannot receive mail. To see a real email, register an account with your own address.

---

## 2. Database Schema

Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate` and never creates tables itself. The whole schema is in `db/init/01-schema.sql`, which the database container runs on its first start. All primary keys are UUIDs.

ENUM types: `user_role`, `match_status`, `enrollment_status`, `group_training_status`, `individual_training_status` and `notification_status`.

Tables:

- `clubs`: name, address, map coordinates (checked to be valid) and `owner_id`, the club's first admin.
- `users`: one club per user, unique email, optional phone, role (default `player`) and `elo_rating` (default 1000).
- `matches`: creator, opponent, date, time, level, status, score, winner (only one of the two players) and the admin who confirmed the result.
- `group_trainings`: coach, date, start and end time (`end_time > start_time`), level and status.
- `group_enrollments`: `main`, `reserve` or `cancelled`; `queue_position` is 1 to 4 for reserves and empty otherwise. A partial unique index on `(group_training_id, player_id) WHERE status IN ('main', 'reserve')` stops a player from signing up twice.
- `individual_trainings`: a coach's time slot with `available`, `booked` or `cancelled` status. `player_id` is set only while the slot is `booked`.
- `email_notifications`: the email queue, with the event type, a `text` payload, status, `retry_count` and `sent_at`.

Indexes cover `club_id`, `coach_id`, `player_id` and the training and match dates, which every schedule and overlap check filters on.

## 3. Running Tests

### Full Suite (Unit + PostgreSQL Integration Tests via Testcontainers)

By default, integration tests start an isolated `postgres:16-alpine` container via Testcontainers (`@ServiceConnection`), which runs `db/init/01-schema.sql` the same way the Docker Compose database does. The tests then validate the Hibernate schema (`ddl-auto=validate`) and truncate the tables between tests, with no dependency on local PostgreSQL credentials.

```bash
cd backend
./mvnw test
```

### Run Only Integration Tests

```bash
cd backend
./mvnw test -Dtest="TennisClubManagerApplicationTests,*IntegrationTest"
```

### Run Only Unit Tests (no Docker required)

```bash
cd backend
./mvnw test -Dtest="!*IntegrationTest,!TennisClubManagerApplicationTests"
```

### Running Integration Tests Against an External Isolated PostgreSQL Instance (without Docker)

If Docker is unavailable locally, you can point the integration tests at a dedicated PostgreSQL 16 database that has only the schema loaded:

```bash
createdb tennis_club_test
psql -d tennis_club_test -f db/init/01-schema.sql
cd backend
./mvnw test \
  -Dtest.postgres.external=true \
  -Dspring.datasource.url=jdbc:postgresql://localhost:5432/tennis_club_test \
  -Dspring.datasource.username=postgres \
  -Dspring.datasource.password=postgres
```

---

## 4. Integration Test Coverage

- **`TennisClubManagerApplicationTests`**: Verifies full Spring Boot context startup and that Hibernate `ddl-auto=validate` accepts the schema script.
- **`UserProfileIntegrationTest`**: `GET /api/users/me` and `GET /api/users/me/export` with a real login: own data and upcoming activity only, the export as a file, no password hash, no other users' emails and nothing from another club.
- **`MatchApiIntegrationTest`**: a match from invitation to confirmed result through `POST /api/matches`, `/accept`, `PATCH /api/matches/{id}`, `/result` and `/confirm-result`: Elo changes only after the admin confirms (1000 and 1000 become 1016 and 984), and a second confirmation returns 409.
- **`IndividualTrainingApiIntegrationTest`**: coach and player names on individual trainings, and the coach's own schedule at `GET /api/individual-trainings/mine`.
- **`TrainingDatabaseIntegrationTest`**: Real JPA repository tests covering CRUD for all 3 training tables (`group_trainings`, `group_enrollments`, `individual_trainings`), Foreign Key enforcement, partial unique indexes (and re-booking after cancellation), `CHECK` constraints, and transaction rollback on error.
- **`TrainingConcurrencyIntegrationTest`**: Multi-threaded PostgreSQL tests with synchronized start latches and deadlock timeouts covering all 6 concurrency scenarios:
  1. Concurrent double booking of the same individual slot.
  2. Concurrent enrollment for the 4th (last) main spot in a group training.
  3. Concurrent overlapping individual and group bookings by the same player.
  4. Concurrent overlapping group and individual schedule creation for the same coach.
  5. Concurrent main-player cancellation (reserve auto-promotion) and overlapping individual booking by the reserve player.
  6. Concurrent booking of two overlapping individual trainings by the same player.
