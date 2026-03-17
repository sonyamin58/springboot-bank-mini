## Project Context
- Spring Boot 3 REST API (Bank Mini)
- Core features: JWT auth, accounts, balance ops (topup/withdraw/transfer), transaction history (mutasi)
- Infra:
  - RabbitMQ for async email notifications (registration, topup, withdraw, transfer in/out) using HTML template `src/main/resources/templates/email-base.html`
  - Redis for login rate limiting (3 attempts / 10 minutes per username) and caching account detail
  - Health endpoints: `/api/health/summary`, `/api/health/database`, `/api/health/rabbitmq`, `/api/health/redis`
- Security: JWT with subject = userId, claim username; rate limit on signin
- Caching: `account-detail` cache; evicted on topup/withdraw (per account) and transfer (both accounts)
- Tech: Java 21, Spring Boot 3.3, Maven; tests with H2 profile (application-test)

## Status (done)
- Global ApiResponse wrapper for controllers (auth/health/account)
- Redis-enabled login rate limiter and account detail cache
- Email notifications use unified HTML template with header/footer
- Health checks cover DB, RabbitMQ, Redis

## Next steps (planned)
- Optionally reset login rate limiter counter after successful login
- Add richer email content (logo/balance/reference) if needed
- Consider distributed cache config hardening (TTL) and production Redis settings
