# Special Day Reminder

A Java web application for managing personal events and important dates, planning daily activities, and sending scheduled email reminders.

The application uses Spring MVC, JSP, Hibernate, and MySQL. It also includes an AI-assisted message-writing feature powered by the Groq API.

> **Project status:** This repository contains a legacy Spring MVC application. The security-hardening work is being developed on the `security/hardening-pass-1` branch and its draft pull request. Review [SECURITY.md](SECURITY.md) and complete its migration and credential-rotation steps before deploying that branch.

## Contents

- [Features](#features)
- [Technology stack](#technology-stack)
- [Architecture](#architecture)
- [Prerequisites](#prerequisites)
- [Configuration](#configuration)
- [Database preparation](#database-preparation)
- [Build](#build)
- [Deploy to Apache Tomcat](#deploy-to-apache-tomcat)
- [Using the application](#using-the-application)
- [Security notes](#security-notes)
- [Troubleshooting](#troubleshooting)
- [Contributing](#contributing)

## Features

- **Account management:** user registration, sign-in, email OTP verification, profile management, and password recovery.
- **Personal events:** create, view, edit, and delete birthdays, anniversaries, and other important dates.
- **Calendar:** view events in a calendar-oriented interface.
- **Day planner:** create daily plans and view planner notifications.
- **Scheduled email reminders:** configure reminder emails for selected recipients and dates.
- **Festival content:** display festival images and allow administrators to upload festival images.
- **Administration:** administrator sign-in, dashboard, analytics, user listing, shared event management, and profile management.
- **AI-assisted writing:** generate occasion messages and chat with an AI writing assistant when a Groq API key is configured.

Feature availability depends on valid database records and the required external service configuration.

## Technology stack

| Area | Technology |
|---|---|
| Language | Java 17 |
| Build | Apache Maven |
| Web application | Java Servlet / JSP |
| MVC framework | Spring Framework 5.3 |
| Persistence | Hibernate 5.6 |
| Database | MySQL |
| Database connectivity | MySQL Connector/J |
| Validation | Bean Validation / Hibernate Validator |
| Password hashing | Spring Security Crypto (BCrypt) |
| Email | JavaMail (`javax.mail`) |
| AI integration | Groq chat completions API |
| Frontend | HTML, CSS, JavaScript, JSP, JSTL, Bootstrap |
| Packaging | WAR |
| Servlet namespace | `javax.servlet` (Servlet 4.0 compatible container) |

## Architecture

The project is a traditional layered Spring MVC web application:

```text
Browser
  |
  | HTTP requests / JSP pages / AJAX
  v
Spring MVC Controllers
  |
  v
Services and application utilities
  |
  v
DAO / Hibernate persistence
  |
  v
MySQL database

External integrations:
  - SMTP server for email and OTP delivery
  - Groq API for AI-assisted message generation
```

The main source locations are:

| Location | Responsibility |
|---|---|
| `src/main/java/com/sdr/controller/` | MVC controllers and request handling |
| `src/main/java/com/sdr/service/` | Application services and business operations |
| `src/main/java/com/sdr/dao/` | Data-access operations |
| `src/main/java/com/sdr/entity/` | Hibernate entities |
| `src/main/java/com/sdr/allUtils/` | Shared utilities such as email and image handling |
| `src/main/java/com/sdr/ai/` | AI provider integration |
| `src/main/webapp/WEB-INF/jsp/` | JSP views |
| `src/main/webapp/assets/` | Frontend styles, scripts, and static assets |
| `src/main/webapp/WEB-INF/` | Servlet and Spring XML configuration |
| `db/migration/` | Manually applied SQL migration scripts |

## Prerequisites

Install the following software:

1. **JDK 17** (the Maven compiler is configured for Java 17).
2. **Apache Maven 3.8+**.
3. **MySQL 8.x** and a database account for this application.
4. **Apache Tomcat 9.x** or another compatible Servlet 4.0 container. This application uses the `javax.servlet` namespace; Tomcat 10+ uses Jakarta packages and is not a drop-in replacement.
5. A modern browser.
6. An SMTP account/provider if email verification and scheduled email delivery are required.
7. A Groq API key if the AI features are required.

An IDE such as IntelliJ IDEA, Eclipse, or Visual Studio Code is optional.

## Configuration

Do not put passwords, API keys, or other secrets in source files. Supply the following values to the application server process through environment variables or a secrets manager.

| Environment variable | Required? | Description |
|---|---:|---|
| `SDR_DB_URL` | Yes | JDBC URL for the MySQL database |
| `SDR_DB_USERNAME` | Yes | MySQL application username |
| `SDR_DB_PASSWORD` | Yes | MySQL application password |
| `SDR_SMTP_USERNAME` | For email | SMTP authentication username |
| `SDR_SMTP_PASSWORD` | For email | SMTP password or app password |
| `SDR_SMTP_FROM` | No | Sender email address; defaults to SMTP username |
| `SDR_SMTP_HOST` | No | SMTP host; defaults to `smtp.gmail.com` |
| `SDR_SMTP_PORT` | No | SMTP port; defaults to `587` |
| `GROQ_API_KEY` | For AI | API key for Groq |

Example JDBC URL:

```text
jdbc:mysql://localhost:3306/SDR?useSSL=true&requireSSL=true&serverTimezone=UTC
```

Use the correct hostname, database name, TLS configuration, and certificate settings for your environment. Create a dedicated least-privilege MySQL user; do not run the application as `root`.

### Windows PowerShell example

The following sets values only for the current PowerShell process. Replace placeholders with local values; do not commit real credentials.

```powershell
$env:SDR_DB_URL = "jdbc:mysql://localhost:3306/SDR?useSSL=true&requireSSL=true&serverTimezone=UTC"
$env:SDR_DB_USERNAME = "sdr_app"
$env:SDR_DB_PASSWORD = "<your-database-password>"

$env:SDR_SMTP_USERNAME = "<your-smtp-username>"
$env:SDR_SMTP_PASSWORD = "<your-smtp-app-password>"
$env:SDR_SMTP_FROM = "<sender-email>"
$env:SDR_SMTP_HOST = "smtp.gmail.com"
$env:SDR_SMTP_PORT = "587"

$env:GROQ_API_KEY = "<your-groq-api-key>"
```

Start Tomcat from a process that inherits these environment variables. Setting variables in a terminal does not automatically configure a Tomcat service that is already running under a different Windows service account.

More deployment guidance, the exact schema migration, and credential-rotation instructions are in [SECURITY.md](SECURITY.md).

## Database preparation

1. Start MySQL.
2. Create the application database (for example, `SDR`).
3. Create a dedicated database user and grant only the permissions required by the application.
4. Prepare the application's base schema using the schema definition maintained by your project/deployment. This repository currently configures Hibernate with `hibernate.hbm2ddl.auto=validate`; it validates the schema and does **not** create or update tables automatically.
5. For the security-hardening branch, back up the database and apply the migration below before starting the updated application.

The security-hardening branch includes:

```sql
ALTER TABLE users
    ADD COLUMN reset_otp_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN reset_otp_attempts INT NOT NULL DEFAULT 0;
```

The migration file is `db/migration/V20261216__verified_password_reset.sql`. It is currently a manual migration; no automatic migration runner is configured. Do not apply it twice to a database where these columns already exist.

## Build

From the repository root (the directory containing `pom.xml`), run:

```bash
mvn clean verify
```

To create the deployable WAR without running the full verification lifecycle:

```bash
mvn clean package
```

The WAR output is:

```text
target/SDR.war
```

## Deploy to Apache Tomcat

1. Build the WAR using the commands above.
2. Configure the database and external-service environment variables for the Tomcat process.
3. Ensure the MySQL database and required schema are ready.
4. Copy `target/SDR.war` into Tomcat's `webapps` directory, or deploy it through the Tomcat Manager.
5. Start or restart Tomcat and inspect its logs for startup/configuration errors.
6. Open the deployed application. With the default WAR name, the context path is normally:

   ```text
   http://localhost:8080/SDR/
   ```

Use HTTPS and valid TLS certificates outside local development. The application uses the `javax.servlet` API, so use Tomcat 9 rather than Tomcat 10/11 unless the application is migrated to Jakarta EE.

## Using the application

- Register a user account and complete the email OTP verification flow.
- Sign in to manage personal events and profile information.
- Use the calendar and day planner to review dates and daily activities.
- Configure scheduled email reminders where SMTP is available.
- Use AI-assisted message writing only when `GROQ_API_KEY` is configured.
- Administrator features require a separately provisioned administrator account.

Do not create production administrator accounts by inserting plaintext passwords. Administrator passwords must be stored using the application's BCrypt password-hashing flow.

## Security notes

Security-sensitive deployment requirements:

- Rotate any SMTP, database, or API credentials that were ever committed to Git history. Removing a secret from the current files does not revoke it or erase it from previous commits.
- Keep environment files and secret material out of version control.
- Use HTTPS, secure database connections, least-privilege database credentials, and a properly configured SMTP provider.
- Apply the required SQL migration after taking a database backup.
- Test authentication, authorization, CSRF-protected forms/AJAX, uploads, password recovery, and scheduled jobs in a staging environment before production.
- The security-hardening branch is a first pass, not a security certification. Review the remaining production work in [SECURITY.md](SECURITY.md).

## Troubleshooting

| Symptom | Things to check |
|---|---|
| Application fails during startup | Confirm JDK/Tomcat compatibility and that all required database environment variables are present in the Tomcat process. |
| Database connection fails | Check MySQL status, JDBC URL, database name, firewall, username/password, and TLS configuration. |
| Hibernate schema validation fails | Confirm the base schema exists and that the security migration has been applied exactly once. |
| Email OTPs or reminders are not delivered | Check SMTP credentials, sender address, host/port, provider restrictions, and outbound network access. |
| AI assistant reports that it is unavailable | Confirm `GROQ_API_KEY` is set for the Tomcat process and the server can reach the Groq API. |
| Uploads fail | Check the Servlet multipart limits, file size/dimensions, writable web application storage, and available disk space. |
| Requests return HTTP 403 | Confirm the page includes the current CSRF token and AJAX requests send `X-CSRF-Token`; do not disable CSRF protection as a workaround. |
| Application works locally but not as a service | Remember that Windows services and IDE-launched servers can have different environment variables, working directories, permissions, and Java versions. |

## Contributing

1. Create a feature or bug-fix branch from the agreed base branch.
2. Keep credentials and personal data out of commits, logs, screenshots, and test fixtures.
3. Make focused changes and include tests for new business or security behaviour.
4. Run `mvn clean verify` before opening a pull request.
5. Describe database migrations, environment variables, and deployment impacts in the pull request.

For security concerns, follow the private reporting process configured for this GitHub repository rather than publishing exploitable details in a public issue.
