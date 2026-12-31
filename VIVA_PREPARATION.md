# CampusConnect viva preparation

For a live demonstration, sign in as an organizer and create a draft. Submit it and switch to the administrator to approve it. Sign in as a student, open the event and register. For attendance and certification, use an event that is currently in progress or has finished.

### 1. What does Spring Boot do in this project?

It configures the servlet server, MVC, JPA and related components and starts them from CampusConnectApplication.

### 2. What is a dependency in Maven?

A library the project needs to compile, run or test. pom.xml declares dependencies and the Boot parent manages most versions.

### 3. What is dependency injection?

Spring constructs a class and supplies the collaborators listed in its constructor, such as repositories in Participation.

### 4. Why use constructor injection?

It makes required collaborators explicit and lets tests supply dependencies without changing private fields.

### 5. What does MVC stand for?

Model, View and Controller. CampusPages puts data in the model, and Thymeleaf renders it in a view.

### 6. What is a REST controller?

It handles HTTP endpoints that return data directly. ApiController returns DTOs as JSON and certificate downloads as PDF.

### 7. Why do you use two kinds of controllers?

Pages need HTML templates and redirects. API clients need structured data. Both entry points use the same services.

### 8. What does @Service do?

It identifies a Spring-managed component responsible for business operations such as registering for an event.

### 9. What does @Repository mean here?

Spring Data generates implementations for JpaRepository interfaces and converts many data-layer failures to Spring exceptions.

### 10. What is JPA?

A Java standard for mapping classes to relational data and managing that data.

### 11. What is Hibernate?

The JPA implementation that generates SQL and manages entity state during a transaction.

### 12. What does @Entity do?

It tells JPA that instances of that class correspond to rows in a database table.

### 13. What is a primary key?

A stable identifier for a row. TrackedEntity defines a generated numeric ID for most domain entities.

### 14. What is a foreign key?

A database link that requires a referenced row to exist. Many event rows can refer to one organizer.

### 15. Where is a one-to-one relationship used?

A registration can have one attendance record, certificate or feedback record. The database enforces uniqueness.

### 16. Where is a many-to-one relationship used?

Many events can belong to one department or category and be created by the same organizer.

### 17. What is an index?

A data structure used to find rows more efficiently. Event status and start time are indexed for event discovery.

### 18. What is an enum?

A fixed collection of values. EventStatus names the allowed event states and is stored by name.

### 19. What is a DTO?

A data transfer object. Forms and Views define input and output records that isolate the API from entity internals.

### 20. Why avoid returning Account directly?

It contains the BCrypt password hash and other internal fields. AccountView exposes only intended fields.

### 21. What is Thymeleaf?

A Java template engine that renders server-side HTML and can insert form actions, model values and shared fragments.

### 22. What is a Thymeleaf fragment?

A reusable piece of a template. The site navigation, event cards and status badges use fragments.

### 23. Why use local CSS and JavaScript?

The application works without a front-end CDN. JavaScript handles the mobile menu and confirmation behavior.

### 24. What does Bean Validation check?

It checks declarative constraints such as email format, required values, rating range and text lengths.

### 25. Where is an event deadline validated?

Events.save checks the ordering of the deadline, start and end. Participation.register checks the current time again.

### 26. What is the difference between validation and authorization?

Validation checks whether input is acceptable. Authorization checks whether that user is allowed to perform the action.

### 27. How does a student create an account?

A valid signup calls Accounts.signup, which normalizes the email, compares passwords and assigns STUDENT.

### 28. How are duplicate email addresses handled?

The service checks normalized email, and MySQL enforces a unique constraint even if two requests race.

### 29. What is Spring Security?

It authenticates sessions and protects routes. The services also enforce account roles and event ownership.

### 30. How is a session used?

After login, the browser sends a session cookie so the server can find the authenticated identity on later requests.

### 31. What is BCrypt?

A salted password hashing algorithm. SecurityConfig uses it to verify submitted passwords without storing plaintext.

### 32. What is CSRF?

A request forged from another site using the browser's existing login. The server requires a matching CSRF token for state-changing requests.

### 33. How do you prevent a student from becoming an admin through signup?

The public signup service assigns STUDENT. The signup DTO has no role field.

### 34. How are organizer privileges granted?

An administrator creates an organizer account and enables it after approval.

### 35. Why are ownership checks still required?

Two organizers share a role but manage different events. The service checks the event's organizer ID.

### 36. What is a transaction?

A group of database changes that succeeds together or rolls back together.

### 37. How are concurrent seat requests handled?

The service locks the event row, counts held seats and saves the registration within the same transaction.

### 38. Why do pending registrations hold seats?

A pending approval reserves capacity so confirming several pending students cannot overbook the event.

### 39. What triggers an event cancellation notification?

The event service changes eligible registrations to cancelled and creates persistent notifications in the same transaction.

### 40. How do you prevent venue conflicts?

The booking service locks the venue row, checks confirmed time overlaps and saves the decision before releasing the lock.

### 41. How does QR check-in work?

An organizer opens a short-lived window. A signed-in student submits the code and must have a confirmed registration.

### 42. Why store the check-in token digest?

The database stores a comparison value instead of a reusable check-in secret. The organizer receives the temporary code when creating the window.

### 43. Who can issue a certificate?

An administrator or the event's organizer can issue it after completion to a confirmed participant marked present.

### 44. What does public certificate verification show?

It shows the name printed on the certificate, event, date, department, issuer and verification ID.

### 45. What is an audit log?

It records the actor and change for administrative and organizer decisions, including attendance corrections.

### 46. How does feedback avoid duplicate submissions?

The service checks attendance and completion, then writes a feedback row linked to a unique registration.

### 47. What is Swagger UI?

It renders Springdoc's OpenAPI specification and lets a signed-in developer exercise the JSON API locally.

### 48. What does HTTP 409 mean?

The request conflicts with the existing state, such as a full event or overlapping booking.

### 49. What does the concurrency test prove?

Two simultaneous attempts for the same last seat result in one reservation and one conflict on MySQL.

### 50. Where should I study the project first?

Start with signup, then event approval, then the registration lock, and finally the attendance and certificate flow.
