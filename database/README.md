# Database

This folder is reserved for database-specific documentation,
schema exports, setup scripts, and database maintenance resources.

## Current database migration location

The existing Spring Boot Flyway migrations remain in:

`../backend/Embedding-and-Vector-Database/src/main/resources/db/migration/`

- `V1__create_app_users.sql`
- `V2__create_password_reset_tokens.sql`

Keep these migrations in the backend classpath unless the
Flyway configuration is deliberately changed and verified.

Do not store database passwords, connection strings, or secrets here.
