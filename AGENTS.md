# AGENTS.md: AI Agent Guide for spring-aurora-demo

## Architecture Overview

This is a **Spring Boot 3 + JdbcClient + Aurora PostgreSQL** application. Key distinction: **no ORM** (no Hibernate/JPA). Direct JDBC with manual row mapping.

```
REST Controller → Service Layer → Repository (JdbcClient) → Aurora PostgreSQL
```

- **Why JdbcClient?** Lightweight, strong SQL control, Aurora IAM auth flexibility
- **Why custom DataSource?** To enable AWS IAM token rotation (15-min expiry) via HikariCP configuration
- **Why no ORM?** Better SQL control, simpler for straightforward CRUD, faster context switching

### Configuration Flow
1. **AuroraProperties** (record-based config class, scanned via `@ConfigurationPropertiesScan`)
   - Supports `aurora.*` prefix from `application.yml`
   - Includes nested `Pool` record for HikariCP tuning
   - All properties support env var overrides (e.g., `AURORA_HOST`, `AURORA_IAM_AUTH`)

2. **DataSourceConfig** (manual bean configuration)
   - Builds HikariConfig with Aurora-specific tuning:
     - **SSL required** for Aurora IAM auth
     - **Max lifetime 14min** (safety margin below 15min IAM token expiry)
     - **Connection test query** to validate against writer/reader endpoints
   - If `iam-auth=true`: generates fresh IAM token instead of storing password
   - If `iam-auth=false`: uses plain password (basic mode)

3. **JdbcClient bean** created from DataSource

## Data Model & Persistence

**Key class: `Product.java` (record)**
- All fields immutable via Java record
- Constructor overload for creates (no id/timestamps—DB sets via defaults)
- `@NotBlank` and `@Positive` annotations validate on controller input

**ProductRepository patterns:**
- All queries use **named parameters** (`:id`, `:keyword`, `:name`)
- Row mapping via static method reference `ProductRepository::mapRow` (not lambda chains)
- SQL templates use text blocks (triple quotes)
- ILIKE for case-insensitive search (PostgreSQL-specific)
- GeneratedKeyHolder for INSERT...RETURNING id pattern

**Example—save operation:**
```java
// Insert returns generated ID via keyHolder
var keyHolder = new GeneratedKeyHolder();
jdbcClient.sql("INSERT INTO products (...) VALUES (...)")
    .param("name", product.name())
    // ... more params
    .update(keyHolder, "id");
Long id = keyHolder.getKeyAs(Long.class);
return findById(id).orElseThrow();  // Fetch fresh row
```

## Service & Transaction Boundaries

**ProductService.java** defines:
- **Class-level `@Transactional(readOnly=true)`** for default query methods
- **Method-level `@Transactional`** (no readOnly) on create/update/delete
- Exception handling: throws `NoSuchElementException` if entity not found (caught by controller handler)

```java
@Service
@Transactional(readOnly = true)  // Default for all methods
public class ProductService {
    @Transactional  // Overrides class-level, enables writes
    public Product create(Product product) { ... }
}
```

## REST Endpoints

**ProductController.java:**
- `GET /api/products` — list all (or search if `?search=keyword`)
- `GET /api/products/{id}` — fetch one
- `POST /api/products` — create (201 with Location header)
- `PUT /api/products/{id}` — update
- `DELETE /api/products/{id}` — delete (204 No Content)
- Exception handler: `NoSuchElementException` → 404 Not Found

## Testing Approach

**TestContainers Integration** (see `ProductRepositoryTest.java`):
- Uses `org.testcontainers:postgresql` with Alpine image (`postgres:16-alpine`)
- `@Testcontainers` + `@Container` + `@ServiceConnection` auto-wires test DB
- `@AutoConfigureTestDatabase(replace=NONE)` prevents Spring from overriding the test container connection
- Schema auto-runs via `spring.sql.init.mode=always` and `schema-locations`
- No fixtures needed—tests use minimal setup within each test

**Build/Test Commands:**
```bash
# Build
mvn clean package

# Run tests only
mvn test

# Run app locally (uses application.yml defaults)
mvn spring-boot:run

# Verify with curl after start
curl http://localhost:8080/api/products
curl http://localhost:8080/actuator/health
```

## Project-Specific Conventions

1. **Records over @Data/@Getter/@Setter** — Product is a record, configs are records. Immutable by design.
2. **No @Autowired** — Use constructor injection everywhere. All beans are autowired implicitly.
3. **Named parameters in SQL** — Never use `?` placeholders. Use `:paramName` with `.param()` calls.
4. **Static method references for mappers** — Use `ProductRepository::mapRow`, not inline lambdas.
5. **SQL templates as text blocks** — Multi-line SQL uses triple quotes for readability.
6. **IAM auth token generation in config** — Token is generated eagerly at config time, not lazily. Rotation happens at connection creation via HikariCP lifecycle.

## Key Files & Entry Points

| File | Purpose |
|------|---------|
| `AuroraApplication.java` | Spring Boot entry point, enables `@ConfigurationPropertiesScan` |
| `config/AuroraProperties.java` | Typed configuration from `aurora.*` prefix |
| `config/DataSourceConfig.java` | HikariCP + IAM auth setup—**read if adding connection features** |
| `repository/ProductRepository.java` | JdbcClient CRUD patterns—**model for new queries** |
| `service/ProductService.java` | Transaction & exception boundaries |
| `controller/ProductController.java` | REST mappings & global exception handler |
| `application.yml` | Environment-driven config (`AURORA_HOST`, `AURORA_IAM_AUTH`, etc.) |
| `schema.sql` | DDL run on startup; includes index on name column |
| `ProductRepositoryTest.java` | Integration test template for data layer |

## Common Agent Tasks

### Adding a New Endpoint
1. Add query method to `ProductRepository` (use named params + `.query(ProductRepository::mapRow)`)
2. Add service method to `ProductService` (with appropriate `@Transactional` annotation)
3. Add REST method to `ProductController`, validate input
4. Add test in `ProductRepositoryTest`

### Modifying Database Schema
1. Update `schema.sql` (DDL will re-run on next app startup due to `spring.sql.init.mode=always`)
2. Update `Product` record if fields change
3. Update `ProductRepository.mapRow()` row mapper
4. Tests use embedded PostgreSQL, so schema applies automatically

### Debugging Aurora Connection Issues
- Check `application.yml`: host, port, database, username, IAM setting
- Logs show SQL statements (set `logging.level.org.springframework.jdbc=DEBUG`)
- If IAM auth enabled: verify AWS credentials in environment (`aws sts get-caller-identity`)
- MaxLifetime safety check: must be < 15min to prevent IAM token expiry mid-transaction

### Extending Configuration
1. Add new field to `AuroraProperties` record
2. Add env var mapping in `application.yml` (e.g., `new-setting: ${NEW_SETTING:default}`)
3. Use in `DataSourceConfig.java` bean setup
4. No need for reinitialize Spring—`@ConfigurationProperties` handles property reloading

## Dependencies Overview

| Dependency | Role |
|------------|------|
| `spring-boot-starter-web` | REST controller support |
| `spring-boot-starter-jdbc` | JdbcClient |
| `postgresql` | PostgreSQL JDBC driver |
| `software.amazon.awssdk:rds` + `:auth` | IAM token generation |
| `spring-boot-starter-validation` | Jakarta validation (`@NotBlank`, etc.) |
| `spring-boot-starter-actuator` | Health endpoints |
| `testcontainers` | Embedded DB for tests |

## Debugging Tips for Agents

- **Enable SQL logging**: `logging.level.org.springframework.jdbc=DEBUG` in `application.yml`
- **Check transaction propagation**: Method-level `@Transactional` overrides class-level
- **IAM token expiry**: If connections drop after ~15min, token has expired; HikariCP should auto-reconnect
- **Schema issues**: Schema runs on every startup if `spring.sql.init.mode=always`; check idempotence (use `CREATE TABLE IF NOT EXISTS`)
- **Named parameters**: Never forget `.param("name", value)` per parameter or JdbcClient throws at execution

