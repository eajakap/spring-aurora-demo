# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

A more detailed agent-oriented guide lives in `AGENTS.md` (architecture deep-dives, file-by-file purpose, common task playbooks). Read it when you need full context — this file only captures the essentials.

## Commands

```bash
mvn clean package          # full build
mvn test                   # run all tests
mvn -Dtest=ProductRepositoryTest test                          # single test class
mvn -Dtest=ProductRepositoryTest#methodName test               # single test method
mvn spring-boot:run        # run app (uses application.yml + env var defaults)
```

Smoke-check a running instance: `curl http://localhost:8080/api/products` and `curl http://localhost:8080/actuator/health`.

Tests use **Testcontainers** (`postgres:16-alpine`) — Docker must be running locally. `schema.sql` is applied automatically via `spring.sql.init.mode=always`.

## Architecture

**Spring Boot 3 + JdbcClient + Aurora PostgreSQL — no ORM.** Flow: `Controller → Service → Repository (JdbcClient) → Aurora`.

The non-obvious parts that span multiple files:

- **Manual DataSource wiring.** `DataSourceAutoConfiguration` is *excluded* in `application.yml`. `config/DataSourceConfig.java` builds the HikariCP `DataSource` itself so it can rotate AWS IAM auth tokens. When `aurora.iam-auth=true`, a fresh IAM token is generated at config time via `software.amazon.awssdk:rds`. **HikariCP `maxLifetime` is hard-capped at 14 min** (below the 15-min IAM token expiry) — do not raise it without also adjusting the token rotation strategy.
- **Typed config via record.** `config/AuroraProperties.java` is a Java record with a nested `Pool` record, picked up by `@ConfigurationPropertiesScan` on `AuroraApplication`. Every property has an env-var override (e.g. `AURORA_HOST`, `AURORA_IAM_AUTH`).
- **Transaction boundaries.** `ProductService` is annotated `@Transactional(readOnly=true)` at the class level; write methods (`create`/`update`/`delete`) override with method-level `@Transactional`. Adding a new write method without overriding will silently run read-only.
- **Not-found handling.** Service throws `NoSuchElementException`; `ProductController` has an `@ExceptionHandler` that maps it to 404. Don't introduce a parallel exception type without wiring the handler.

## Project conventions

These are enforced by example — match them when adding code:

1. **Records, not Lombok `@Data`** for models and config.
2. **Constructor injection only** — no `@Autowired`.
3. **Named JDBC parameters** (`:name`) with `.param("name", value)`. Never `?` placeholders.
4. **Static method-reference row mappers** (`ProductRepository::mapRow`), not inline lambdas.
5. **SQL as text blocks** (triple-quoted strings) for multi-line queries.
6. **Inserts use `GeneratedKeyHolder`** + a follow-up `findById` to return the persisted row. See `ProductRepository.save` for the canonical pattern.

## Schema changes

`src/main/resources/schema.sql` runs on every startup (`spring.sql.init.mode=always`). DDL must be idempotent (`CREATE TABLE IF NOT EXISTS`, etc.). When changing schema, also update the `Product` record and `ProductRepository.mapRow`.