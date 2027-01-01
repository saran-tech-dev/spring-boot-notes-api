# FirstAPI — Spring Boot Notes REST API

[![CI](https://github.com/saran-tech-dev/spring-boot-notes-api/actions/workflows/ci.yml/badge.svg)](https://github.com/saran-tech-dev/spring-boot-notes-api/actions/workflows/ci.yml)

A cloud-deployed backend REST API built with **Java 25** and **Spring Boot 4.2.1**, featuring stateless JWT authentication, role-based authorization, PostgreSQL persistence, Redis caching and rate limiting, Swagger OpenAPI documentation, Dockerized deployment, and automated GitHub Actions CI.

## Live Links

| Resource | URL |
| :--- | :--- |
| **Base URL** | `https://your-firstapi-url.onrender.com` |
| **Health Check** | `https://your-firstapi-url.onrender.com/actuator/health` |
| **Swagger UI** | `https://your-firstapi-url.onrender.com/swagger-ui/index.html` |

> **Cold-start note:** On free cloud tiers, Render sleeps after ~15 minutes of inactivity and Neon scales to zero after ~5 minutes. The first request after an idle period typically takes ~50+ seconds to wake the service and database.

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Runtime** | Java 25 (Eclipse Temurin `25.0.5.1`) |
| **Framework** | Spring Boot `4.2.1` (Web MVC, Security, Data JPA, Data Redis, Actuator, Validation) |
| **Persistence** | PostgreSQL via Neon Serverless (SSL/TLS) & Hibernate ORM `7.4.18.Final` |
| **Cache & Rate Limiting** | Redis via Upstash (TLS, Lettuce, 5s connect/read timeouts) |
| **Authentication** | Stateless JWT (`JwtService` + `JwtAuthFilter`) |
| **API Docs** | SpringDoc OpenAPI / Swagger UI |
| **Testing & CI** | JUnit 5, Mockito, Spring Mock MVC test utilities, GitHub Actions |
| **Deployment** | Docker on Render Web Service |

## Architecture

```mermaid
flowchart LR
    Client[Client / Postman / Browser] -->|HTTPS| API[Render Web Service<br/>Spring Boot 4.2.1 API]
    API --> Filter[JwtAuthFilter & SecurityConfig]
    Filter -->|Check limits| RL[RateLimitService]
    RL -->|TLS / 5s timeout| Redis[(Upstash Redis<br/>Cache & Rate Limits)]
    API -->|JPA / SSL| DB[(Neon PostgreSQL<br/>Users & Notes)]
    RenderProbe[Render Health Probe] -->|/actuator/health/liveness| API
```

## Key Engineering Features

* **Stateless JWT Auth & RBAC:** `JwtAuthFilter` parses `Authorization: Bearer <token>` headers, extracts the subject and role claim via `JwtService`, and populates `SecurityContextHolder` with `ROLE_` authorities.
* **Resilient Redis Rate Limiting:**
  * Auth requests (e.g., `/login`): **10 requests / 60s** keyed per client IP (reading `X-Forwarded-For` behind Render's proxy).
  * API requests (e.g., `/notes`): **60 requests / 60s** keyed per authenticated username.
  * Blocked responses return HTTP **`429 Too Many Requests`**, a **`Retry-After`** header, and a JSON payload containing `retryAfterSeconds`.
  * Missing Redis TTLs (`-1`) automatically self-heal to the 60s window.
  * **Fail-open behavior:** If Redis becomes unreachable, requests log the skip and proceed instead of taking down the API.
* **Hardened Public Actuator:** Exposes **only** `/actuator/health` with `show-details=never`, returning `{"groups":["liveness","readiness"],"status":"UP"}`. Render monitors `/actuator/health/liveness` so idle checks do not unnecessarily wake Neon PostgreSQL.
* **Fast-Fail Cloud Configuration:** Uses `5s` Redis connect/read timeouts and environment-variable overrides for `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_PASSWORD`, `JWT_SECRET`, and `PORT` so local and cloud configurations stay cleanly separated with no secrets committed.

## Core Endpoints

| Method | Path | Auth Required | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/register` | No | Register a new user account |
| `POST` | `/login` | No | Authenticate and receive a JWT (rate-limited by IP) |
| `POST` | `/notes` | Bearer JWT | Create a new note (rate-limited by user) |
| `GET` | `/notes` | Bearer JWT | Fetch notes for the authenticated user (rate-limited by user) |
| `GET` | `/actuator/health` | No | Combined liveness & readiness health check (`show-details=never`) |
| `GET` | `/actuator/health/liveness` | No | Lightweight liveness probe used by Render |
| `GET` | `/swagger-ui/index.html` | Depends on security config | Interactive OpenAPI documentation |

*(Additional CRUD routes, if enabled, are listed live inside Swagger UI.)*

## Quick Smoke Test

Replace `BASE_URL` with your live Render URL (or `http://localhost:8080` locally) and adjust JSON field names if your request DTOs differ:

```bash
BASE_URL="[https://your-firstapi-url.onrender.com](https://your-firstapi-url.onrender.com)"

# 1. Verify health (expect {"groups":["liveness","readiness"],"status":"UP"})
curl -i "$BASE_URL/actuator/health"

# 2. Verify internal endpoints remain hidden (expect 401 or 404)
curl -i "$BASE_URL/actuator/env"

# 3. Register & login (example payload fields)
curl -X POST "$BASE_URL/register" \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","password":"StrongPassword123"}'

curl -X POST "$BASE_URL/login" \
  -H "Content-Type: application/json" \
  -d '{"username":"demo","password":"StrongPassword123"}'

# 4. Call protected notes endpoints using the JWT returned from /login
TOKEN="<paste-jwt-here>"
curl -X POST "$BASE_URL/notes" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"title":"First Cloud Note","content":"Stored in Neon PostgreSQL"}'

curl -H "Authorization: Bearer $TOKEN" "$BASE_URL/notes"
```

## Repository Structure

```text
spring-boot-notes-api/
├── .github/
│   └── workflows/
│       └── ci.yml                 # Automated Maven unit tests on JDK 25
├── firstapi/                      # Maven project root
│   ├── mvnw / mvnw.cmd
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/saran/firstapi/
│       │   ├── FirstapiApplication.java
│       │   ├── JwtAuthFilter.java
│       │   ├── JwtService.java
│       │   ├── RateLimitService.java
│       │   ├── SecurityConfig.java
│       │   ├── NoteRepository.java
│       │   └── UserRepository.java
│       ├── main/resources/
│       │   └── application.properties
│       └── test/java/com/saran/firstapi/
│           ├── RateLimitServiceTest.java
│           ├── JwtAuthFilterTest.java
│           └── FirstapiApplicationTests.java
└── README.md
```

## Running Locally

### Prerequisites
* **JDK 25** (e.g., Eclipse Temurin 25) with `JAVA_HOME` pointing to the JDK 25 directory
* Local **PostgreSQL** instance with a `notesdb` database
* A **Redis** instance (or Upstash Redis credentials)

### Environment Variables

| Variable | Local Default | Cloud (Render) | Description |
| :--- | :--- | :--- | :--- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/notesdb` | Neon pooled JDBC URL (`?sslmode=require`) | PostgreSQL connection URL |
| `DB_USERNAME` | `postgres` | Neon role username | Database username |
| `DB_PASSWORD` | *(required)* | Neon role password | Database password |
| `REDIS_PASSWORD` | *(required)* | Upstash Redis password | Redis authentication secret |
| `JWT_SECRET` | *(required)* | Strong random secret | Signing key for JWT tokens |
| `PORT` | `8080` | `10000` (injected by Render) | HTTP server port |

### Start & Test (Windows PowerShell)

```powershell
cd firstapi

# Set required local secrets in the current terminal session
$env:DB_PASSWORD = "<your-local-postgres-password>"
$env:REDIS_PASSWORD = "<your-redis-password>"
$env:JWT_SECRET = "<your-jwt-secret>"

# Run unit tests (no database or Redis connection required)
.\mvnw.cmd test

# Start the API server
.\mvnw.cmd spring-boot:run
```

## Testing & CI

* **`RateLimitServiceTest`** (4 unit tests): verifies first-request TTL assignment, `429` with real remaining TTL (`Retry-After`), missing-TTL self-healing, and fail-open behavior on Redis exceptions.
* **`JwtAuthFilterTest`** (3 unit tests): verifies `X-Forwarded-For` IP parsing, valid Bearer JWT authentication and `ROLE_` population, and `429` short-circuiting on both auth and API paths.
* **`FirstapiApplicationTests`**: `@SpringBootTest` context loader marked `@Disabled` at the class level so unit test runs and CI do not require live PostgreSQL/Redis credentials.
* **GitHub Actions (`.github/workflows/ci.yml`):** triggers on every push and pull request to `main`, installs Eclipse Temurin JDK 25 with Maven caching, and executes `./mvnw -B test` inside `firstapi/`.

## Roadmap

* [ ] Add unit tests for `JwtService` (generation, expiry, and tampered-token handling)
* [ ] Upgrade rate limiting to an atomic Redis Lua script to remove check-then-expire races under concurrency
* [ ] Add Testcontainers-based integration tests for PostgreSQL and Redis
* [ ] Benchmark PostgreSQL-only vs. Redis cache-aside performance (p50/p95/p99 latency, cache hit ratio, RPS) using k6 or JMeter

## Author

**Saran Rajput** — [GitHub (@saran-tech-dev)](https://github.com/saran-tech-dev)
