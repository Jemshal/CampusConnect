# CampusConnect
## Smart College Event and Resource Management System

### Abstract

CampusConnect is a web application for publishing college activities, managing registrations and resources, recording attendance and issuing participation certificates. It gives students, organizers and administrators a shared view of an event's lifecycle with role-specific permissions.

### Introduction and problem statement

College events are frequently announced through posters or messaging groups. Details become hard to find after additional messages arrive, students miss deadlines, and coordinators assemble spreadsheets for approval, attendance and certificates. Managing several separate records also makes it difficult to confirm which venue is available or how many students attended.

### Proposed system and objectives

The application provides a searchable event catalog and an approval process before publication. Students can book seats, review registration status, check in and collect certificates. Organizers manage their own events and participants. Administrators oversee accounts, approvals, venues, availability, reports and audit records. The design places validation and authorization in the backend so both pages and APIs apply the same rules.

### System requirements and technology stack

The application requires a Java 17-compatible JDK, Maven, MySQL 8, and a modern browser. Eclipse imports the existing Maven project. The backend uses Spring MVC, Spring Security with BCrypt, Bean Validation, JPA and Hibernate. Thymeleaf renders server-side HTML with local CSS and JavaScript. Springdoc renders OpenAPI documentation in the development profile.

### Architecture and data flow

```mermaid
flowchart TD
    U["Browser or API client"] --> SEC["Spring Security"]
    SEC --> MVC["MVC controllers"]
    SEC --> REST["REST controller"]
    MVC --> SERVICE["Service layer"]
    REST --> SERVICE
    SERVICE --> DB["JPA repositories and MySQL"]
    MVC --> VIEW["Thymeleaf HTML"]
    REST --> JSON["DTO, JSON or PDF"]
```

On sign-in, Spring Security authenticates the email and BCrypt password hash, then associates the identity with a session. An event registration request is validated and sent to the participation service. The service locks the event, checks status, eligibility, deadline and capacity, saves the registration, and writes the corresponding notification. The UI displays the returned registration status. The same service is called by the API.

### Use cases

| Actor | Main use cases |
|---|---|
| Visitor | View the catalog and event details, verify certificates, create a student account |
| Student | Register or cancel a seat, view activity, check in, download a certificate, give feedback |
| Organizer | Create and submit events, review registrations, request equipment, mark attendance, publish results and issue certificates |
| Administrator | Manage accounts and catalog, approve events and bookings, inspect feedback, view reports and audit history |

### Modules

| Module | Implementation |
|---|---|
| Authentication | Session login, CSRF, BCrypt, public student registration and administrator-controlled organizers |
| Event discovery and workflow | Filtered, paginated discovery with capacity, deadlines, eligibility, banners and approval states |
| Participation | Automatic or reviewed registrations, unique attendance, short-lived QR check-in, PDF certificates and feedback |
| Resources | Venues and exclusive equipment with collision checks when confirming bookings |
| Communication | Persistent notification inbox, unread counts, mark as read, event and deadline reminders |
| Reporting | Database-derived dashboards, department counts, monthly event activity, attendance rates and audit history |
| API | JSON DTOs and development Swagger for the session-based API |

### ER diagram and schema

The main relationships run from departments and categories to events, from users and events to registrations, and from each registration to at most one attendance record, one certificate and one feedback entry. The full [ER diagram and schema](DATABASE_DESIGN.md) include bookings, results, notifications, audit records and banner storage.

### API and testing

The [API documentation](API_DOCUMENTATION.md) describes endpoint groups, status codes and authentication. Tests cover input validation, duplicate records, permissions and real MySQL transactions. The [test report](TEST_REPORT.md) records the results and verification limits for this implementation.

### Limitations and future enhancements

The application is designed around one college deployment. Notifications appear in the app. Students authenticate through email and password. Department membership is self-declared at signup. Attendance corrections are audited. QR check-in requires a student device to reach the application URL. Future extensions could add a waitlist, email delivery, campus single sign-on and a formal production migration pipeline.

### Conclusion

CampusConnect consolidates event discovery, approval, registration, attendance and certification into a single application. Shared service rules and database constraints preserve consistency across the browser and API.
