# ProblemSpace

People report problems, others confirm "I have this too", and anyone can propose a solution.
A problem only closes when the people affected verify that the fix worked.

**Status:** in development. The backend starts, creates its database and serves the list of categories.

## Stack

Java 21, Spring Boot 4.2, PostgreSQL 16, Flyway, Docker. A React + TypeScript frontend is planned.

## Run it locally

You need JDK 21 and Docker. Maven comes with the project through `mvnw`.

```sh
docker compose up -d       # start PostgreSQL
cd backend
./mvnw spring-boot:run     # start the API (Windows: mvnw.cmd spring-boot:run)
```

Then open http://localhost:8080/api/categories.

`docker compose down` stops the database and keeps its data. Adding `-v` deletes the data too.

## Test

```sh
cd backend
./mvnw verify
```

Docker must be running: the tests start their own temporary PostgreSQL and never touch your local data.

## Layout

| Path | What it holds |
| --- | --- |
| `compose.yaml` | The local PostgreSQL database |
| `backend/pom.xml` | Dependencies and build settings |
| `backend/src/main/resources/application.yml` | App settings, including the database connection |
| `backend/src/main/resources/db/migration` | SQL migrations, run in order at startup |
| `backend/src/main/java/com/problemspace` | Java code, one package per feature |

To change the schema, add a new file such as `V2__add_something.sql`. Never edit a migration that has
already run: Flyway stores a checksum of each one and refuses to start if it changed.

## Configuration

| Variable | Default |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/problemspace` |
| `DB_USERNAME` | `problemspace` |
| `DB_PASSWORD` | `problemspace` |
