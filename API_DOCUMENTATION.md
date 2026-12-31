# CampusConnect REST API

The development profile exposes [Swagger UI](http://localhost:8080/swagger-ui/index.html) and [OpenAPI JSON](http://localhost:8080/v3/api-docs). Sign in through [the login page](http://localhost:8080/login) in the same browser before using protected endpoints.

## Authentication and CSRF

The application uses the `JSESSIONID` session cookie. Form login takes `email` and `password` at `POST /login`. Sign out with `POST /logout`. For a separate REST client, request `GET /api/auth/csrf`, preserve its session cookies, and submit the token as a form parameter or with the returned header for writes. After sign-in or sign-out, fetch a fresh token. In the dev profile Swagger sends the `XSRF-TOKEN` cookie value in the `X-XSRF-TOKEN` header. The public registration endpoint applies CSRF as well.

## Endpoints

| Module | Paths and methods |
|---|---|
| Auth and profile | `GET /api/auth`, `GET /api/auth/csrf`, `POST /api/auth/register`, `GET /api/users/me`, `PUT /api/users/me` |
| Events | `GET /api/events`, `GET /api/events/{id}`, `GET /api/events/managed`, `POST /api/events`, `PUT /api/events/{id}`, `PATCH /api/events/{id}/status`, multipart `POST /api/events/{id}/banner` |
| Registration | `GET /api/registrations`, `POST /api/registrations/{eventId}`, `DELETE /api/registrations/{id}`, `GET /api/events/{id}/participants`, `PATCH /api/registrations/{eventId}/{id}` |
| Attendance | `GET /api/attendance`, `POST /api/attendance/{event}/window`, `POST /api/attendance/{event}/check-in`, `PUT /api/attendance/{event}/{registration}`, `GET /api/events/{id}/metrics` |
| Certificates | `GET /api/certificates`, `PUT /api/certificates/{event}/{registration}`, `GET /api/certificates/{code}/download`, public `GET /api/certificates/verify/{code}` |
| Feedback and results | `GET` and `POST /api/feedback/{event}`, `GET /api/events/{id}/results`, `PUT /api/results/{event}` |
| Notifications | `GET /api/notifications`, `GET /api/notifications/unread`, `PATCH /api/notifications/{id}`, `PATCH /api/notifications/read-all` |
| Catalog | `GET /api/departments`, `GET /api/categories`, `GET /api/venues`, `GET /api/resources` |
| Bookings | `GET` and `POST /api/bookings/event/{event}`, `PATCH /api/bookings/{id}` |
| Administration | `GET /api/admin/users`, `POST /api/admin/organizers`, `PATCH /api/admin/users/{id}`, `GET` and `POST /api/admin/catalog/{kind}`, `PUT /api/admin/catalog/{kind}/{id}`, `GET /api/admin/bookings`, `GET /api/admin/audit`, `GET /api/admin/reports` |
| Dashboards | `GET /api/dashboard`, roles receive different metrics |

Catalog kinds are `DEPARTMENTS`, `CATEGORIES`, `VENUES` and `RESOURCES`. Event discovery accepts `q`, `category`, `department`, `interCollege`, `status` and zero-based `page`. Paginated responses return `items`, `page`, `totalPages` and `total`. Event times in payloads use ISO local date-time in the configured campus zone.

## Example requests

```json
{"name":"Maya Joseph","email":"maya@example.test","password":"choose-a-password","confirmPassword":"choose-a-password","departmentId":1}
```

Send this document to `POST /api/auth/register`. The response includes the assigned account ID and `STUDENT` role. It never includes a password or hash.

```json
{"status":"APPROVED","note":"Venue and schedule confirmed"}
```

Send this document to `PATCH /api/events/{id}/status` using an administrator session after the organizer submits the event for approval. The response is the current event DTO.

| HTTP code | Meaning |
|---|---|
| 200 | Request completed and returned data |
| 201 | A record was created |
| 204 | The update completed without a response body |
| 400 | Malformed values or validation errors |
| 401 | Authentication required |
| 403 | Insufficient permission or invalid CSRF token |
| 404 | The record is unavailable to the current request |
| 409 | The action conflicts with the current data or workflow |
| 500 | Unexpected server error |

Field validation returns a problem detail with `status`, `detail` and optional `errors` containing the failing field names and messages.
