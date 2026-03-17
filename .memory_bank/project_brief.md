## Project Brief
Bank Mini API adalah layanan REST Spring Boot 3 untuk kebutuhan perbankan sederhana: registrasi/login JWT, detail akun, topup/withdraw/transfer, dan riwayat transaksi (mutasi). Infrastruktur mencakup:
- RabbitMQ untuk notifikasi email asinkron (registrasi, topup, withdraw, transfer in/out) dengan template HTML (`src/main/resources/templates/email-base.html`).
- Redis untuk rate limiting login (3x/10 menit per username) dan cache detail akun (dievict saat topup/withdraw dan kedua akun saat transfer).
- Health checks: `/api/health/summary`, `/api/health/database`, `/api/health/rabbitmq`, `/api/health/redis`.
- JWT: subject=userId, claim username; Redis rate limiter di Auth signin.
- Global ApiResponse wrapper di Auth/Account/Health; paginasi mutasi dengan meta.
- Tech: Java 21, Spring Boot 3.3, Maven; test profile H2.

### Next development suggestions
- Reset rate-limit counter otomatis setelah login sukses (call `loginRateLimiter.reset`).
- Tambah detail email (saldo akhir, nomor referensi) + brand/logo di template.
- Atur TTL cache account detail dan gunakan Redis ACL/SSL untuk production.
- Tambah audit logging dan pengecekan IP/device untuk auth/rate limiting.
- Tambah endpoint /actuator/health/info terintegrasi dengan custom health jika diperlukan.
