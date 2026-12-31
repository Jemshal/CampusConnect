# CampusConnect test report

Verification was performed on Windows with JDK 17 and MySQL 8.0.46.

| Verification | Result |
|---|---|
| Java 17 compilation | Application and test sources compiled against cached dependencies. |
| JUnit standalone execution | 12 tests discovered. Six passed, six MySQL workflow tests were skipped, and none failed. |
| Unit coverage | Signup field validation, QR image structure, PDF structure and the public verification link. |
| Spring MVC rendering | Public and student pages, organizer workspace sections, administrator pages and role-based web access passed using MockMvc and fixture data. |
| MySQL DDL | Hibernate generated the MySQL schema. A disposable MySQL 8.0.46 instance applied it and created all 15 tables. |
| JavaScript syntax | The local JavaScript passed `node --check`. |
| Normal Maven test command | Dependency resolution was blocked. The configured Spring Security artifacts and the Surefire JUnit provider were unavailable to this environment. The offline verification used Boot 4.2.1 with cached Spring Security artifacts from the preceding patch release and the local JUnit Platform runner. |
| Live MySQL workflows and browser session | Pending. The execution environment denied loopback connections to MySQL and the embedded Tomcat network listener. |

The integration suite covers real account creation, authentication, role enforcement, API validation, event approval, registration deadlines, concurrent seat allocation, attendance, PDF downloads, feedback, venue conflicts and exclusive-resource conflicts. The suite skips unless `CAMPUS_TEST_DB_URL` points to a dedicated MySQL schema named `campusconnect_test`.

Use the [README.md](README.md) setup to run the Maven build and optional MySQL suite on the development machine. Use a reachable `CAMPUS_BASE_URL` when validating QR check-in with a phone. Browser responsive layout and physical QR scanning need a live local run.
