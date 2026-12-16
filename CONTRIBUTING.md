# Enterprise RAG Document Assistant - Contribution Guidelines

## Team Structure

This project is divided into five modules for five members.

1. Module 1 - Document Upload and Processing
2. Module 2 - Embeddings and Vector Database
3. Module 3 - AI and RAG Answer Generation
4. Module 4 - Backend and Data Access
5. Module 5 - Frontend and Final Integration

## Rules

1. Each member must work primarily on their assigned module.
2. Do not directly push to main.
3. Use individual feature branches.
4. Create pull requests for integration.
5. Do not delete or overwrite another member's code.
6. Add tests for new functionality.
7. Never commit .env files, API keys or passwords.
8. Coordinate changes to shared interfaces.
9. Keep database migrations in backend/Embedding-and-Vector-Database/src/main/resources/db/migration.
10. Do not create duplicate Spring Boot applications for individual modules.

## Integration

All modules must integrate into one Enterprise RAG Document Assistant application.

The team must agree on API contracts, shared DTOs, database structures and dependency versions before integration.
