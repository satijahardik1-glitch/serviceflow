# ServiceFlow - Java backend (Spring Boot 3, Java 21)

A full Java rewrite of the FastAPI backend. **The REST API is identical** (same URLs, JSON field names, status codes
and error shapes), so the React frontend works unchanged.

| Concern | Technology |
|---|---|
| Web / API | Spring Boot 3.3, Spring MVC, Bean Validation |
| Database | Spring Data JPA (Hibernate 6), **Flyway** migrations, PostgreSQL in production, and in-memory H2 for `spring-boot:run` |
| Auth | Spring Security (stateless), JWT (jjwt), BCrypt, role-based access (`customer` / `technician` / `admin`) |
| Security extras | Fernet-encrypted ID numbers (wire-compatible with the Python backend), rate limiting + login lockout, CSP/HSTS headers, row locks against double-booking |
| Tests | JUnit 5, MockMvc integration tests on in-memory H2 |

## Run it on your computer (Windows)

1. Install Java 21 and Maven (once), then open a **new** terminal:
   ```powershell
   winget install EclipseAdoptium.Temurin.21.JDK
   winget install Apache.Maven
   java -version      # should say 21
   mvn -version
   ```
2. Build the frontend once (the backend serves it):
   ```powershell
   cd frontend
   npm install
   npm run build
   ```
3. Start the backend:
   ```powershell
   cd ..\backend-java
   mvn spring-boot:run
   ```
4. Open http://localhost:8000. On first start (empty database, development mode) demo data is loaded:

   | Role | Email | Password |
   |---|---|---|
   | Admin | admin@serviceflow.com | `Admin@123` |
   | Customer | neha@example.com | `Customer@123` |
   | Technician | rajesh@serviceflow.com | `Tech@1234` |

   `mvn spring-boot:run` activates the `dev` profile. Its in-memory H2 database resets when the app stops. Set `DATABASE_URL` to use a persistent database.

Run the tests with `mvn test`.

## Project layout

```
backend-java/src/main/java/com/serviceflow/
├── ServiceFlowApplication.java
├── config/      AppProperties, ConfigGuard (fails fast on unsafe production config), SecurityConfig, WebConfig (serves the SPA)
├── security/    JwtService, JwtAuthFilter, RateLimitFilter, SecurityHeadersFilter, SlidingWindowLimiter
├── crypto/      Fernet (AES-128-CBC + HMAC), FieldCrypto
├── engine/      DiagnosisEngine, MatchingEngine   <- pure Java, framework-free business rules
├── domain/      JPA entities   (User, TechnicianProfile, ServiceCategory, DiagnosisRule, Booking, Review, SavedTechnician)
├── repo/        Spring Data repositories
├── service/     AuthService, CatalogService, TechnicianService, BookingService, AdminService, RatingService
├── web/         REST controllers, DTO records, Mapper, GlobalExceptionHandler
└── bootstrap/   DemoDataSeeder (dev only), AdminBootstrap (production first admin)
src/main/resources/db/migration/V1__init.sql
```

## Configuration (environment variables)

| Variable | Default | Notes |
|---|---|---|
| `ENVIRONMENT` | `development` | `production` enforces strong secrets, disables demo data, adds HSTS + CSP |
| `DATABASE_URL` | In-memory H2 in `dev`, file-based H2 otherwise | JDBC form, e.g. `jdbc:postgresql://host:5432/db?sslmode=require` |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | `sa` / empty | Credentials are separate in JDBC |
| `SECRET_KEY` | dev default | Signs JWTs. 32+ random characters in production |
| `ENCRYPTION_KEY` | derived (dev only) | Fernet key (32 random bytes, url-safe base64). **Required in production; back it up** |
| `CORS_ORIGINS` | localhost | Your public https origin(s), comma separated, never `*` |
| `ACCESS_TOKEN_EXPIRE_MINUTES` | `480` | |
| `RATE_LIMIT_ENABLED` | `true` | |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` | empty | If set, that admin is created on startup when missing (password 12+ chars). Remove afterwards |
| `FRONTEND_DIST` | `../frontend/dist` | Folder of the built React app |
| `PORT` | `8000` | |

Generate secrets (any machine with Python):
```powershell
python -c "import secrets; print(secrets.token_urlsafe(48))"                      # SECRET_KEY
python -c "import os,base64; print(base64.urlsafe_b64encode(os.urandom(32)).decode())"  # ENCRYPTION_KEY
```

## Deploying

Vercel cannot run a Java server. Use any container host (Render, Railway, Fly.io, a VPS) with the included image:

```bash
docker build -f Dockerfile.java -t serviceflow-java .
```
or locally with PostgreSQL: `docker compose -f docker-compose.java.yml up -d --build`.

**Render:** New -> Web Service -> your repo -> Runtime *Docker* -> Dockerfile path `Dockerfile.java`, then set the variables above.

**Using your existing Neon database:** convert the Neon string
`postgresql://USER:PASSWORD@HOST/neondb?sslmode=require&channel_binding=require` into three variables:
```
DATABASE_URL=jdbc:postgresql://HOST/neondb?sslmode=require
DATABASE_USERNAME=USER
DATABASE_PASSWORD=PASSWORD
```
(drop `channel_binding`). Flyway is configured with `baseline-on-migrate`, so a database already created by the Python/Alembic
backend is adopted as-is: same tables, the same BCrypt password hashes and, with the same `ENCRYPTION_KEY`, the same encrypted ID
numbers. A brand-new empty database is created by `V1__init.sql`.

## Differences from the Python backend
- Unauthenticated calls to unknown `/api/...` paths return 401 (Spring Security) instead of 404.
- Everything else (URLs, JSON, status codes, validation/error shapes, pagination headers) is the same.
