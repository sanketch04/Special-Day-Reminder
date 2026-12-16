# Security hardening and deployment notes

This branch introduces security controls for the legacy Java 17 / Spring MVC / Hibernate application. Apply the deployment steps below before running the updated build.

## Required runtime configuration

Do not commit credentials. Provide these values through the application server's environment or a secret manager:

| Variable | Purpose |
|---|---|
| `SDR_DB_URL` | JDBC URL for the SDR database |
| `SDR_DB_USERNAME` | Dedicated application database account |
| `SDR_DB_PASSWORD` | Application database password |
| `SDR_SMTP_USERNAME` | SMTP username |
| `SDR_SMTP_PASSWORD` | SMTP password or provider app password |
| `SDR_SMTP_FROM` | Optional sender address; defaults to SMTP username |
| `SDR_SMTP_HOST` | Optional SMTP host; defaults to `smtp.gmail.com` |
| `SDR_SMTP_PORT` | Optional SMTP port; defaults to `587` |
| `GROQ_API_KEY` | Optional Groq API key for AI message generation |

Example JDBC URL (adapt host, database, TLS certificates, and parameters to the deployment):

```text
jdbc:mysql://localhost:3306/SDR?useSSL=true&requireSSL=true&serverTimezone=UTC
```

Use a dedicated database account with only the permissions the application needs. Do not run the application as MySQL `root`. For production, use validated TLS certificates rather than disabling certificate checks.

On Windows PowerShell, environment variables for the current terminal can be set as follows (replace the placeholders locally; do not commit real values):

```powershell
$env:SDR_DB_URL = "jdbc:mysql://localhost:3306/SDR?useSSL=true&requireSSL=true"
$env:SDR_DB_USERNAME = "sdr_app"
$env:SDR_DB_PASSWORD = "<set-a-secret>"
$env:SDR_SMTP_USERNAME = "<smtp-account>"
$env:SDR_SMTP_PASSWORD = "<smtp-app-password>"
$env:SDR_SMTP_FROM = "<sender-address>"
$env:GROQ_API_KEY = "<groq-api-key>"
```

The application intentionally fails at startup if required database settings are absent. Email delivery fails closed when SMTP settings are absent.

## Database change required before deployment

Back up the database first, then apply:

```sql
ALTER TABLE users
    ADD COLUMN reset_otp_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN reset_otp_attempts INT NOT NULL DEFAULT 0;
```

The same statements are tracked in `db/migration/V20261216__verified_password_reset.sql`. The project does not currently include a migration runner, so this SQL must be applied manually before deploying. Hibernate schema mode is now `validate`; the app will not silently alter a production schema.

## Credential rotation required

The previous repository revision included SMTP credentials in source and default MySQL root credentials in its Spring XML configuration. Removing them from the current source does not remove them from Git history.

1. Revoke the previously committed SMTP app password immediately and issue a new one.
2. Rotate any database credentials that were used with the previous configuration. Create a dedicated least-privilege application account.
3. Review Git history and repository access. If those credentials were ever used outside a disposable development environment, treat them as compromised.
4. Rotate any API keys that may have been committed elsewhere in the repository or its history.

Rewriting public Git history to purge old secrets is a separate repository operation and may disrupt existing clones. Do not rely on history cleanup instead of rotating the credentials.

## Administrator password compatibility

The former administrator authentication code compared the submitted password directly with the stored value. The new service verifies BCrypt hashes. To avoid locking out existing administrators, a successful login using a legacy plaintext value immediately replaces that value with a BCrypt hash. This is a transition only; all administrator creation/reset flows must store BCrypt hashes. Administrators who do not log in remain on legacy values until migrated.

## Security behavior changed in this branch

- OTPs are generated with `SecureRandom`; password-reset OTPs are BCrypt-hashed in the database, expire, are one-time-use, require OTP verification before password reset, and are disabled after five failed attempts.
- Registration OTP attempts are limited per session, and verification is tied to the exact normalized email address being registered.
- Password reset and login responses avoid exposing account existence.
- User event and scheduled-email operations enforce the signed-in owner.
- Admin-only pages and admin event operations require an administrator session.
- WhatsApp reminder and AI endpoints require an authenticated user and validate request size / fields.
- Uploaded profile/festival images are limited by size and dimensions, decoded as JPEG/PNG, re-encoded, and renamed with a server-generated UUID.
- Destructive delete routes now use POST rather than GET.
- Database and SMTP secrets are externalized; AI provider errors and raw responses are no longer logged back to users.

## Remaining production-readiness work

This first pass is not a complete security certification. Before production release, complete and test:

- Verify the synchronizer-token CSRF filter across every JSP form and JavaScript/AJAX state-changing request during staging. This branch validates tokens globally; newly added forms and AJAX calls must continue sending `_csrf` or `X-CSRF-Token`.
- Login, OTP-send, and password-reset rate limiting across IP/account/device boundaries (session-only OTP attempt limits do not stop distributed abuse).
- Move profile uploads out of the public web root and review the previously committed files under `src/main/webapp/uploads/profile`. These historical binaries remain tracked in Git history.
- Review authorization for every controller and background scheduler, add integration tests for IDOR/role boundaries, and ensure responses do not serialize passwords, OTPs, or private fields.
- Upgrade the legacy Spring 5 / Hibernate 5 / `javax.*` stack to a currently supported framework line. This requires a planned `javax.*` to `jakarta.*` migration and Servlet-container compatibility work; it should not be mixed into a small security patch without test coverage.
- Pin and scan transitive dependencies, container/server versions, TLS configuration, database grants, and production secrets.

## Verification status

A GitHub Actions Maven verification workflow is included. A successful build still does not replace functional, migration, authorization, CSRF, upload, and deployment testing against a staging environment.
