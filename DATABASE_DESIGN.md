# CampusConnect database design

CampusConnect uses a MySQL 8 schema named `campusconnect`. JPA entities define the tables, foreign keys, indexes and constraints. Most rows use an auto-generated BIGINT primary key and track creation and update timestamps. Event banners use generated string IDs.

## Entity relationship diagram

```mermaid
erDiagram
    DEPARTMENTS ||--o{ USERS : contains
    DEPARTMENTS ||--o{ EVENTS : hosts
    EVENT_CATEGORIES ||--o{ EVENTS : classifies
    USERS ||--o{ EVENTS : organizes
    VENUES o|--o{ EVENTS : hosts
    EVENTS ||--o{ EVENT_REGISTRATIONS : receives
    USERS ||--o{ EVENT_REGISTRATIONS : submits
    EVENT_REGISTRATIONS ||--o| ATTENDANCE : records
    EVENT_REGISTRATIONS ||--o| CERTIFICATES : qualifies
    EVENT_REGISTRATIONS ||--o| FEEDBACK : receives
    EVENTS ||--o{ EVENT_RESULTS : publishes
    EVENTS ||--o{ RESOURCE_BOOKINGS : requests
    VENUES o|--o{ RESOURCE_BOOKINGS : reserves
    RESOURCES o|--o{ RESOURCE_BOOKINGS : reserves
    USERS ||--o{ NOTIFICATIONS : receives
    USERS ||--o{ AUDIT_LOGS : acts
```

## Schema and principal constraints

| Table | Main fields and constraints |
|---|---|
| `users` | Name, normalized unique email, BCrypt hash, role, optional department, interests and enabled state |
| `departments` | Unique name and availability |
| `event_categories` | Unique name and availability |
| `events` | Organizer, category, department, optional venue, schedule, deadline, capacity, eligibility, approval rule, status, review note and attendance token digest with expiry. Indexed by status and start |
| `event_registrations` | Unique student and event pair, with indexed event and status. Pending and confirmed registrations hold a seat |
| `attendance` | Unique registration, present flag, last editor and marking time |
| `certificates` | Unique registration and verification ID. Snapshots the printed recipient, event, department, issuer and event date |
| `feedback` | Unique registration, rating from 1 to 5 and comments |
| `notifications` | Recipient, read state, internal destination, optional unique reminder key. Indexed by recipient and creation time |
| `venues` | Unique name, location, capacity and availability |
| `resources` | Unique equipment name, description and availability. Each entry is exclusive |
| `resource_bookings` | Event, exactly one venue or resource, interval and status. Indexed by target, status and start |
| `event_results` | Unique event and position, winner and achievement |
| `audit_logs` | Actor, action and details. Indexed by creation time |
| `event_banners` | Generated ID, validated content type and image data. An event references its banner by generated ID. Banner replacement saves the new image and deletes the previous image in one transaction |

## Transaction boundaries

Registration submission, cancellation and approval acquire a pessimistic write lock on the event row. Transactions use READ COMMITTED so a registration that acquires the lock after another registration counts the committed seat. The registration pair also has a database unique constraint. The same event lock serializes attendance, certificate issuance, feedback and workflow decisions.

The booking services lock the event and then the venue or exclusive resource before checking confirmed overlaps. The overlap condition is `existing.start < requested.end` and `existing.end > requested.start`. Back-to-back slots are allowed. Event approval uses the same venue lock when it creates the event's reservation. Users, catalog entries and events use status changes for lifecycle management, preserving history and foreign-key relationships.

Event timestamps are entered in the configured campus time zone. Audit, creation and issue times are stored as instants. See [README.md](README.md) for schema initialization and credential configuration.
