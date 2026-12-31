# CampusConnect

CampusConnect is a college event and resource management application for students, organizers and administrators. It uses Spring Boot 4.2.1, Java 17, Spring MVC, Thymeleaf, Spring Security, Spring Data JPA, Hibernate, MySQL and Springdoc OpenAPI. Pages use local HTML, CSS and JavaScript.

## Run locally

1. Install a JDK 17 or later, MySQL 8 and Eclipse with Maven support. The Maven wrapper also works outside Eclipse.
2. Connect to MySQL as an authorized administrator. Create or reuse a development schema. Run the SQL statement below, then use a MySQL account that can read, write and update the development schema. Keep the database password outside source control.

   ```sql
   CREATE DATABASE IF NOT EXISTS campusconnect CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
   ```

3. In PowerShell, open `F:\Code\CampusConnect\CampusConnect`. Set the variables below in the same shell. Replace bracketed values with your own. Omit `CAMPUS_DEMO_PASSWORD` to create only the catalog and optionally the administrator.

   ```powershell
   $env:DB_URL = 'jdbc:mysql://localhost:3306/campusconnect'
   $env:DB_USERNAME = '<your MySQL username>'
   $env:DB_PASSWORD = '<your MySQL password>'
   $env:SPRING_PROFILES_ACTIVE = 'dev'
   $env:CAMPUS_ADMIN_PASSWORD = '<choose a development administrator password>'
   $env:CAMPUS_DEMO_PASSWORD = '<choose a development demo password>'
   .\mvnw.cmd spring-boot:run
   ```

4. Open [CampusConnect](http://localhost:8080/) or [Swagger UI](http://localhost:8080/swagger-ui/index.html). Sign in through the application, then open Swagger in the same browser. Swagger uses the session cookie and sends the development CSRF header on write requests.
5. To scan attendance QR codes from a different device, set `CAMPUS_BASE_URL` to the development server address reachable from that device before startup. The encoded link supports up to 192 ASCII characters. `CAMPUS_ZONE` defaults to `Asia/Kolkata` and controls event and attendance times.

The wrapper requires Maven Central access on its first download. You can also run `mvn spring-boot:run` with an installed Maven and the same environment variables.

## Eclipse setup

Use **File → Import → Maven → Existing Maven Projects**. Select the inner CampusConnect directory containing `pom.xml`. Use **Maven → Update Project** after importing. Set the project JRE to a JDK that supports Java 17. Open **Run Configurations**, create a **Java Application** configuration for `com.campusconnect.CampusConnectApplication`, add the variables above in the **Environment** tab, and run it. The class also works with **Run As → Spring Boot App** if Spring Tools is installed.

## Development accounts

| Role | Account | Password source |
|---|---|---|
| Administrator | `admin@campusconnect.test` | `CAMPUS_ADMIN_PASSWORD` |
| Organizers | `organizer1@campusconnect.test`, `organizer2@campusconnect.test` | `CAMPUS_DEMO_PASSWORD` |
| Students | `student1@campusconnect.test`, `student2@campusconnect.test`, `student3@campusconnect.test` | `CAMPUS_DEMO_PASSWORD` |

Use at least 10 characters and no more than 72 UTF-8 bytes. Initializer accounts are created only under `dev` and only with their corresponding configured passwords. Changing a variable later does not rotate an existing account's password. Administrators can create organizers and explicitly enable them to approve access. The public form creates student accounts. The sample student has a completed attendance record for the Coding Competition, which allows the organizer to demonstrate certificate issuance.

The development profile uses Hibernate schema updates and keeps existing records. Back up important development data before changing the schema. The default profile validates the schema and disables demo seeding and Swagger. For deployment, prepare the schema and provision a real administrator before using the default profile. Set `SESSION_COOKIE_SECURE=true` on HTTPS deployments. Keep demo accounts in a dedicated development database.

## Verify

Run `.\mvnw.cmd test` for the unit and rendered-page suites. To run MySQL workflow tests, create a separate `campusconnect_test` schema, set `CAMPUS_TEST_DB_URL`, `CAMPUS_TEST_DB_USER` and `CAMPUS_TEST_DB_PASSWORD`, then run the same command. The suite requires the dedicated schema name, updates that schema in place, and leaves uniquely named fixtures there.

## Read the code

1. Open `CampusConnectApplication.java` and `application.properties`.
2. Read `entity` and `repository` alongside the database diagram.
3. Follow `Accounts.signup`, `Events.transition`, and `Participation.register`.
4. Follow the same actions from the MVC and REST controllers.
5. Inspect the Thymeleaf templates, security filter chain and workflow tests.

See [PROJECT_REPORT.md](PROJECT_REPORT.md), [DATABASE_DESIGN.md](DATABASE_DESIGN.md), [API_DOCUMENTATION.md](API_DOCUMENTATION.md), [TEST_REPORT.md](TEST_REPORT.md) and [VIVA_PREPARATION.md](VIVA_PREPARATION.md).

## Hosted deployment

See [DEPLOYMENT.md](DEPLOYMENT.md) for the Docker build, Railway configuration and database readiness checks.
