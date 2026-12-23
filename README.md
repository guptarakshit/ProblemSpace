# ProblemSpace

People report problems, others confirm "I have this too", and anyone can propose a solution.
A problem only closes when the people affected verify that the fix worked.

**Status:** in development. The backend has sign-up, login, roles and the list of categories.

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

## Try the login

There is no website yet, but the browser console can stand in for it. Open
http://localhost:8080/api/categories, press F12, choose Console, and paste this:

```js
const post = (url, body, type) => fetch(url, {
  method: 'POST',
  headers: {
    'Content-Type': type,
    'X-XSRF-TOKEN': document.cookie.match(/XSRF-TOKEN=([^;]+)/)[1],
  },
  body,
});

const account = { email: 'adi@example.com', username: 'adi', password: 'correct horse battery' };

console.log('sign up', (await post('/api/auth/signup', JSON.stringify(account), 'application/json')).status);
console.log('log in', (await post('/api/auth/login', new URLSearchParams(account), 'application/x-www-form-urlencoded')).status);
console.log('me', await (await fetch('/api/auth/me')).json());
```

It should print 201, then 204, then your username and role. Sign-up prints 409 if you run it again,
because the account exists.

Nobody can sign up as a moderator. To make one, change the role in the database and log in again:

```sh
docker compose exec postgres psql -U problemspace -c "UPDATE users SET role = 'MODERATOR' WHERE username = 'adi'"
```

## API

| Request | Who | What it does |
| --- | --- | --- |
| `GET /api/categories` | Anyone | Lists the categories |
| `POST /api/auth/signup` | Anyone | Creates an account from JSON: `email`, `username`, `password` |
| `POST /api/auth/login` | Anyone | Logs in with form fields: `email`, `password` |
| `POST /api/auth/logout` | Anyone | Ends the session |
| `GET /api/auth/me` | Logged in | Returns your id, username and role |
| `/api/moderation/**` | Moderators | Reserved; nothing is there yet |

Every `POST` must copy the `XSRF-TOKEN` cookie into an `X-XSRF-TOKEN` header.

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
