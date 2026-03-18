# Bank Mini API

A Spring Boot 3 REST API for a simple digital banking experience: user onboarding, account management, balance operations, and transaction history with JWT security and OpenAPI docs.

## Features
- **Auth**: register, login, refresh JWT tokens.
- **Account**: view account detail for the logged-in user.
- **Balance operations**: top up, withdraw, transfer (with self-transfer guard and balance checks).
- **Transactions**: list all or paginated transaction history (mutasi).
- **Notifications**: email notifications published via RabbitMQ for registration, top-up, withdraw, and transfers (HTML template).
- **Caching & rate limit**: Redis-backed account detail cache and login rate limiter (3 attempts / 10 minutes per user).
- **Observability & docs**: Actuator health endpoint and Swagger UI/OpenAPI 3 docs.

## Tech stack
- Java 21, Spring Boot 3.3
- Spring Web, Spring Security (JWT), Spring Data JPA (PostgreSQL)
- Validation (Jakarta Validation), Lombok
- Spring AMQP (RabbitMQ) for async email notifications
- Spring Mail (MailHog-friendly defaults)
- Springdoc OpenAPI UI
- Test: Spring Boot Test, Spring Security Test, H2 (test profile)

## Prerequisites
- JDK 21
- Maven 3.9+
- PostgreSQL running locally
- RabbitMQ running locally (for email notifications)
- MailHog (or SMTP server) for email testing

## Configuration
Main settings live in `src/main/resources/application.properties`:

```properties
# Server
server.port=3000

# Database
spring.datasource.url=jdbc:postgresql://localhost:5432/bank_mini_db
spring.datasource.username=myuser
spring.datasource.password=mypassword
spring.jpa.hibernate.ddl-auto=update

# JWT
jwt.secret=MySuperSecretKeyForJWTTokenGenerationMustBeAtLeast256BitsLong12345678901234567890
jwt.access.expiration=900000
jwt.refresh.expiration=604800000

# RabbitMQ
spring.rabbitmq.host=localhost
spring.rabbitmq.port=5672
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest

# Mail (MailHog defaults)
spring.mail.host=localhost
spring.mail.port=1025

# Redis
spring.redis.host=localhost
spring.redis.port=6379
spring.redis.username=myuser    # optional; remove if not using ACL
spring.redis.password=rahasia12345
```

> Update the database, RabbitMQ, mail, and JWT values to match your environment before running.
> Update Redis host/port/credentials to match your instance (default uses 6379 with no auth).

## Manual setup & run
1. **Clone & install deps**
   ```bash
   mvn -version   # ensure Maven is available
   ```
2. **Configure DB**: create a PostgreSQL database (default `bank_mini_db`) and user (`myuser/mypassword`), or adjust the properties above.
3. **Start services**: ensure PostgreSQL, RabbitMQ, Redis, and MailHog (or your SMTP server) are running.
4. **Build & run**:
   ```bash
   mvn clean package
   mvn spring-boot:run
   ```
   The API starts on `http://localhost:3000`.
5. **(Optional) Run tests**:
   ```bash
   mvn test
   ```

## Run with Docker Compose
1. **Copy env template (optional)**: adjust `.env` if you need non-default credentials/ports (defaults match the compose file).
2. **Start all services**:
   ```bash
   docker compose up -d --build
   ```
   Services: app (`SERVER_PORT`, default 3000), PostgreSQL, RabbitMQ (+ management UI on `${SPRING_RABBITMQ_MANAGEMENT_PORT:-15672}`), Redis, MailHog (web UI on `${SPRING_MAIL_HOG_PORT:-8025}`).
3. **Check health**: wait a few seconds, then visit `http://localhost:3000/actuator/health` or `http://localhost:3000/swagger-ui.html`.
4. **Stop stack**:
   ```bash
   docker compose down
   ```

Volumes: PostgreSQL (`pgdata`), RabbitMQ (`rabbitmqdata`), and Redis (`redisdata`) persist between runs. Use `docker compose down -v` if you want to remove them.

## API usage
- **Swagger UI**: `http://localhost:3000/swagger-ui.html`
- **OpenAPI JSON**: `http://localhost:3000/v3/api-docs`
- **Health check**: `GET /actuator/health`
- **Infra health**: `GET /api/health/summary` (DB, RabbitMQ, Redis), `/api/health/database`, `/api/health/rabbitmq`, `/api/health/redis`

### Auth endpoints
- `POST /api/auth/signup` — Register
- `POST /api/auth/signin` — Login (returns access & refresh JWT)
- `POST /api/auth/refresh-token` — Refresh access token
  - Login is rate-limited: 3 attempts per 10 minutes per username (Redis-backed).

### Account & transactions (JWT required)
- `GET /api/account/detail` — Current user account detail
- `POST /api/account/topup` — Top up balance
- `POST /api/account/withdraw` — Withdraw balance
- `POST /api/account/transfer` — Transfer to another account
- `GET /api/account/mutasi/all` — All transactions
- `GET /api/account/mutasi/page?page=0&size=10` — Paginated transactions

### Security
- JWT Bearer token required for all non-auth endpoints.
- CORS is open for development (all origins/methods/headers allowed).

### Caching
- Account detail (`getAccountDetail`) cached in Redis, auto-evicted on topup/withdraw and for both sides on transfer.

### Email notifications
- HTML template lives at `src/main/resources/templates/email-base.html` with header/footer.
- Notifications published to RabbitMQ for registration, topup, withdraw, transfer in/out.

## Running with another profile
A `application-test.properties` exists for tests (H2, random port). Override properties via `--spring.profiles.active=test` when needed.

## Notes
- Default Spring Security user (`admin/admin123`) is for development only; primary auth flow uses `/api/auth/signin` with stored users.
- Email notifications are queued via RabbitMQ; ensure consumers/processors are available if you extend this service.
