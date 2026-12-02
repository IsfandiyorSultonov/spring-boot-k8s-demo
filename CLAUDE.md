# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

Spring Boot 4.1.0 REST API on Java 25, providing CRUD operations for a `User` resource, backed by PostgreSQL via Spring Data JPA. Built with Maven.

## Common commands

```bash
# Build (compile + test)
./mvnw clean verify

# Run tests only
./mvnw test

# Run a single test class
./mvnw test -Dtest=UserServiceImplTest

# Run a single test method
./mvnw test -Dtest=UserServiceImplTest#shouldCreateUser_whenEmailIsNotTaken

# Run the app locally (needs Postgres — see Local development below)
./mvnw spring-boot:run

# Start local Postgres for development
docker compose up -d
```

`SpringBootK8sDemoApplicationTests`, `UserDeletionIntegrationTest`, and `TestSpringBootK8sDemoApplication` boot a real Postgres via Testcontainers (`TestcontainersConfiguration`) — Docker must be running for `./mvnw verify`/`./mvnw test` to pass fully. The `UserServiceImplTest`, `UserMapperTest`, and `UserControllerTest` are pure/slice tests and don't need Docker.

Swagger UI is at `http://localhost:8080/swagger-ui.html` once the app is running.

## Local development

`docker-compose.yaml` starts a local PostgreSQL 17 instance. Credentials come from `.env` (git-ignored; defaults: `postgres`/`changeme`). `application.yml` reads the same `POSTGRES_*` env vars, defaulting to those same values, so `docker compose up -d` + `./mvnw spring-boot:run` works out of the box with no extra config.

## Database schema

- **Flyway owns the schema.** Every table is created and changed only through migrations in `src/main/resources/db/migration/`. Hibernate runs with `ddl-auto: validate`, so it never changes the schema; a mismatch between an entity and the migrations fails startup.
- **Migration file naming:** `VyyyyMMdd_HHmm__change_name.sql` (e.g. `V20261018_1431__create_deleted_users.sql`). The double underscore before the description is required by Flyway; a single `_` inside the version reads as a dot (`20261018.1431`).
- Never edit a migration that has already been applied — add a new one. Match column types to what Hibernate expects (`UUID`, `VARCHAR(255)`, `TIMESTAMP(6) WITH TIME ZONE` for `Instant`).
- **Deleted users are archived:** `UserServiceImpl.delete` calls `DeletedUserService.archive` (copies the row into `deleted_users`, keyed by the original user id, `deleted_at` set by JPA auditing) and then hard-deletes from `users`, in one transaction.

## Architecture

Layered, technical-package structure (not feature/domain packages) under `uz.learn.k8s`:

```
controller/   REST controllers (@RestController) — HTTP mapping only, no business logic
service/      Service interfaces
service/impl/ @Service implementations — business logic, transactions
repository/   Spring Data JPA repositories
model/        JPA @Entity classes — data holders only
dto/request/  Request DTOs (Java records + Bean Validation annotations)
dto/response/ Response DTOs (Java records, no entity references)
mapper/       MapStruct mappers (entity <-> DTO), componentModel = "spring"
exception/    Domain exceptions (extend BusinessException) + GlobalExceptionHandler
config/       @Configuration classes (OpenApiConfig, JpaConfig)
```

Flyway migrations live outside the Java packages, in `src/main/resources/db/migration/` (see Database schema above).

Key conventions enforced in this codebase (see `~/.claude/rules/*.md` for the full rationale):

- **Controllers never touch entities or the repository** — they call the service interface (never the `*Impl`) and only exchange DTOs.
- **Mapping is delegated to MapStruct** (`mapper/UserMapper`) — services never hand-roll entity↔DTO conversion.
- **Errors are RFC 7807 `ProblemDetail`** responses via `GlobalExceptionHandler` (`@RestControllerAdvice`), not a custom error-body shape.
- **JPA auditing is enabled** (`config/JpaConfig` + `@EnableJpaAuditing`) — entities carry `@CreatedDate`/`@LastModifiedDate` via `@EntityListeners(AuditingEntityListener.class)`; never set these manually.
- **`@Transactional(readOnly = true)` at the service class level**, overridden per write method — never on controllers or repositories.
- Constructor injection via Lombok `@RequiredArgsConstructor` with `private final` fields — no field injection.
- Config lives in `application.yml` (not `.properties`).

## Testing

Unit tests must follow `~/.claude/rules/unit-tests.md` (flat test classes, given/when/then with named variables, no `var`, `should<Result>_when<Condition>` naming, `@DisplayName`, BDDMockito, AssertJ, etc.) for every test class in this project. Test classes mirror the source package (`service/impl/UserServiceImplTest`, `controller/UserControllerTest`, `mapper/UserMapperTest`), matching the naming convention `<ClassUnderTest>Test`.

- `UserServiceImplTest` — `@ExtendWith(MockitoExtension.class)`, mocks `UserRepository`/`UserMapper`.
- `UserControllerTest` — `@WebMvcTest(UserController.class)` + `@MockitoBean UserService`. Note: `@WebMvcTest`/`@MockitoBean` live under `org.springframework.boot.webmvc.test.autoconfigure` / `org.springframework.test.context.bean.override.mockito` respectively in this Spring Boot 4 modular jar layout — not the pre-4.x packages.
- `UserMapperTest` — plain unit test instantiating the MapStruct-generated `UserMapperImpl` directly.

## Notes on this Spring Boot 4 / Java 25 setup

- Spring Boot 4's modular starters split what used to be `spring-boot-starter-web`/`-test` into finer-grained artifacts (e.g. `spring-boot-starter-webmvc`, `spring-boot-starter-webmvc-test`, `spring-boot-starter-data-jpa-test`). Check `./mvnw dependency:tree` before assuming a class lives in its pre-4.x package.
- MapStruct + Lombok both run as annotation processors; the `maven-compiler-plugin` config in `pom.xml` wires `lombok`, `mapstruct-processor`, and `lombok-mapstruct-binding` explicitly so both process correctly together.

## Docker / Kubernetes

- `Dockerfile` copies a pre-built jar (`target/spring-boot-k8s-demo-0.0.1-SNAPSHOT.jar`) — run `./mvnw clean package` before `docker build`, the image build does not compile the app itself.
- `k8s/` holds the Kubernetes manifests for deploying this app and its Postgres instance: `k8s/config` (ConfigMap for DB env vars), `k8s/depl` (app Deployment), `k8s/statefulset` (Postgres StatefulSet), `k8s/svc` (Services for both). These are deployment artifacts, not part of the app build — only touch them when the task is specifically about the k8s deployment.
- `k8s/plan.md` tracks known gaps in those manifests (password in a ConfigMap instead of a Secret, duplicated credentials between the ConfigMap and the StatefulSet, no resource requests/limits, no liveness/readiness probes) and a prioritized order for fixing them. Read it before changing anything under `k8s/` so you don't redo or contradict that analysis.

## Agent skills

### Issue tracker

Issues are tracked in GitHub Issues on `IsfandiyorSultonov/spring-boot-k8s-demo` (via the `gh` CLI). See `docs/agents/issue-tracker.md`.

### Triage labels

Uses the default triage labels (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
