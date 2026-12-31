# Deploy CampusConnect and MySQL

Use the Dockerfile to build the Java 17 application from the GitHub repository. Create a Railway project with two services. Use a private, persistent MySQL service and expose only the web service with an HTTPS domain.

## Configure the web service

Connect the CampusConnect repository and the `main` branch. Railway can detect the Dockerfile at the repository root. Configure the following variables on the web service. The database reference syntax below assumes the database service is named `MySQL`.

| Variable | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `hosted` |
| `DB_URL` | `jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?sslMode=REQUIRED&connectTimeout=10000&socketTimeout=30000` |
| `DB_USERNAME` | `${{MySQL.MYSQLUSER}}` |
| `DB_PASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `CAMPUS_BASE_URL` | The generated `https://…up.railway.app` address |
| `CAMPUS_ADMIN_EMAIL` | The administrator's email, if provisioning an administrator |
| `CAMPUS_ADMIN_PASSWORD` | A private variable with at least 16 characters and at most 72 UTF-8 bytes, if provisioning an administrator |

Use the database's internal hostname. Keep database credentials in Railway and allow the platform to set `PORT`. Set the health check path to `/healthz` and allow up to 300 seconds for initial startup. The endpoint returns HTTP 200 after application bootstrap and a successful MySQL query.

The hosted profile creates tables in the new MySQL schema, enables secure session cookies, and seeds departments and categories. Set `DB_SCHEMA_MODE=validate` if schema changes are managed separately. Use both administrator settings together to provision the initial account. Keep them private, then remove them from the service variables after provisioning. Removing them leaves the database account active. Hosted deployments keep development demo accounts and Swagger disabled.

## Verify a deployment

1. Check the Docker build and deployment logs for a successful startup.
2. Open the public HTTPS address and confirm the landing page loads.
3. Open `/healthz` and confirm it returns `{"status":"up"}`.
4. Open the student signup page and confirm it shows a department from MySQL.
5. Confirm the DB volume is attached and the database has no public TCP proxy.
6. Sign in as the configured administrator to create an organizer and approve a test event.

Railway's Free plan sleeps idle services. The first request may take longer, and reminder delivery can wait for the application to wake. Check the Railway workspace usage limits before raising service limits or choosing a paid plan.
