# TennisClubManager — PostgreSQL, Flyway Migrations & Integration Tests

## Requirements

- **Java 21+**
- **Docker** (for `docker compose` and Testcontainers integration tests)
- **Maven Wrapper** (`./mvnw` in `backend/`)

---

## 1. Starting PostgreSQL and the Application

Start PostgreSQL 16 and the Spring Boot backend with Docker Compose:

```bash
docker compose up --build
```

Default connection settings (configurable via environment variables):

| Variable | Default |
|---|---|
| `POSTGRES_DB` | `tennis_club_db` |
| `POSTGRES_USER` | `postgres` |
| `POSTGRES_PASSWORD` | `postgres` |
| `DB_URL` | `jdbc:postgresql://localhost:5432/tennis_club_db` |
| `DB_USER` | `postgres` |
| `DB_PASSWORD` | `postgres` |

### Optional Demo Seed Data

Once the application has started and Flyway has created the schema, you can load the demo data for the two sample clubs:

```bash
psql -h localhost -p 5432 -U postgres -d tennis_club_db -f db/seed.sql
```

---

## 2. Database Schema & Flyway Migrations

Hibernate is configured with `spring.jpa.hibernate.ddl-auto=validate`. Schema creation and evolution are managed strictly through versioned Flyway SQL migrations in `backend/src/main/resources/db/migration/`:

- **`V1__initial_schema.sql`** — Core platform tables (`clubs`, `users`, `matches`, `email_notifications`), enum types, and indexes.
- **`V2__training_schema.sql`** — Training module tables, constraints, partial unique indexes, and query-aligned indexes:
  - `group_trainings` (`group_training_status` enum, `CHECK (end_time > start_time)`)
  - `group_enrollments` (`enrollment_status` enum, nullable `queue_position` constrained to `1..4` for `reserve` and `NULL` otherwise, partial unique index `uq_group_enrollments_active` on `(group_training_id, player_id) WHERE status IN ('main', 'reserve')`)
  - `individual_training_slots` (`VARCHAR(20)` status `available`/`booked`/`cancelled`, `CHECK (end_time > start_time)`)
  - `individual_training_reservations` (`VARCHAR(20)` status `booked`/`cancelled`, FK to `individual_training_slots`, partial unique index `uq_individual_training_reservations_active_slot` on `(slot_id) WHERE status = 'booked'`)

### Query-Aligned Indexes

- **Group trainings:** `(club_id, scheduled_date, status, start_time)` and `(club_id, coach_id, scheduled_date, status)`
- **Group enrollments:** partial unique `(group_training_id, player_id) WHERE status IN ('main', 'reserve')`, `(group_training_id, status, queue_position)`, partial reserve queue `(group_training_id, queue_position) WHERE status = 'reserve'`, and `(player_id, status)`
- **Individual slots:** `(club_id, scheduled_date, status, start_time)` and `(club_id, coach_id, scheduled_date, status, start_time)`
- **Individual reservations:** partial unique `(slot_id) WHERE status = 'booked'`, `(slot_id, status, player_id)`, and `(player_id, status)`

---

## 3. Running Tests

### Full Suite (Unit + PostgreSQL Integration Tests via Testcontainers)

By default, integration tests start an isolated `postgres:16-alpine` container via Testcontainers (`@ServiceConnection`), apply Flyway migrations automatically, validate the Hibernate schema (`ddl-auto=validate`), and truncate tables between tests — with no dependency on local PostgreSQL credentials.

```bash
cd backend
./mvnw test
```

### Run Only Integration Tests

```bash
cd backend
./mvnw test -Dtest="TennisClubManagerApplicationTests,TrainingDatabaseIntegrationTest,TrainingConcurrencyIntegrationTest"
```

### Run Only Unit Tests (no Docker required)

```bash
cd backend
./mvnw test -Dtest="!*IntegrationTest,!TennisClubManagerApplicationTests"
```

### Running Integration Tests Against an External Isolated PostgreSQL Instance (without Docker)

If Docker is unavailable locally, you can point the integration tests at a dedicated empty PostgreSQL 16 database:

```bash
cd backend
./mvnw test \
  -Dtest.postgres.external=true \
  -Dspring.datasource.url=jdbc:postgresql://localhost:5432/tennis_club_test \
  -Dspring.datasource.username=postgres \
  -Dspring.datasource.password=postgres
```

---

## 4. Integration Test Coverage

- **`TennisClubManagerApplicationTests`** — Verifies full Spring Boot context startup, Flyway migrations on a clean database, and Hibernate `ddl-auto=validate`.
- **`TrainingDatabaseIntegrationTest`** — Real JPA repository tests covering CRUD for all 4 training tables, Foreign Key enforcement, partial unique indexes (and re-booking after cancellation), `CHECK` constraints, and transaction rollback on error.
- **`TrainingConcurrencyIntegrationTest`** — Multi-threaded PostgreSQL tests with synchronized start latches and deadlock timeouts covering all 5 concurrency scenarios:
  1. Concurrent double booking of the same individual slot.
  2. Concurrent enrollment for the 4th (last) main spot in a group training.
  3. Concurrent overlapping individual and group bookings by the same player.
  4. Concurrent overlapping group and individual schedule creation for the same coach.
  5. Concurrent main-player cancellation (reserve auto-promotion) and overlapping individual booking by the reserve player.
