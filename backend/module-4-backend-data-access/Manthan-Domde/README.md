# Module 4 - Backend and Data Access

**Contributor:** Manthan Domde

## Overview
Handles authentication, authorization, document collections and database access.

## Tech Stack
Java 21, Spring Boot, Spring Security, JWT, PostgreSQL, Flyway

## Features
- User registration and login with BCrypt password hashing
- JWT authentication (HS256, 1 hour expiry by default)
- Role-based access: USER and ADMIN
- Password reset with hashed, single-use tokens (valid for 15 minutes)
- Shared document collections (only ADMIN can create, update or delete)

## API Endpoints

| Method | Endpoint | Access |
|---|---|---|
| POST | /api/auth/register | Public |
| POST | /api/auth/login | Public |
| POST | /api/auth/forgot-password | Public |
| POST | /api/auth/reset-password | Public |
| GET | /api/collections | Logged in |
| GET | /api/collections/{id} | Logged in |
| POST | /api/collections | ADMIN |
| PUT | /api/collections/{id} | ADMIN |
| DELETE | /api/collections/{id} | ADMIN |

## Folder Structure
- `auth/` - registration, login, password reset
- `collection/` - document collections
- `config/` - security and JWT setup
- `repository/` - password reset token data access
- `user/` - earlier user management code (not part of the running app)
- `db/migration/` - users and reset token tables

## Run and Test
This folder is a copy of the module's code. Run it from the main backend:

    cd backend
    mvn test
    mvn spring-boot:run

## Known Limitations
- The frontend does not have a reset password page yet.
- Deleting a collection does not delete its stored document chunks.