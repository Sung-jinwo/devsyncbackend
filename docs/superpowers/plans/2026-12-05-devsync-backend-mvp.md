# DevSync Backend MVP Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Entregar una API Spring Boot funcional para el flujo central de coordinación, bloqueos y recuperación de contexto de DevSync.

**Architecture:** Monolito modular por capacidad de negocio, con seguridad y manejo de errores compartidos. Los casos de uso dependen de puertos propios; JPA, JWT y el proveedor de IA son adaptadores reemplazables.

**Tech Stack:** Java 21, Spring Boot 4.2, Spring MVC, Spring Security 7, Spring Data JPA, PostgreSQL, Flyway, Testcontainers, JUnit 5 y MockMvc.

**Spec:** `docs/superpowers/specs/2026-12-05-devsync-backend-mvp-design.md`

## Global Constraints

- Mantener la API bajo `/api/v1` y usar UUID públicos.
- Aplicar permisos en backend por rol global y membresía del proyecto.
- Mantener la IA detrás de `AiAssistant`; ningún caso de uso depende de un SDK remoto.
- Usar Flyway como única fuente del esquema y `ddl-auto=validate`.
- Seguir TDD: cada comportamiento nuevo debe fallar primero por la razón esperada.
- El directorio actual no contiene metadatos Git; los puntos de commit quedan como checkpoints hasta que el usuario inicialice el repositorio.

## Review Focus

- Un usuario autenticado pero ajeno al proyecto recibe `403` sin confirmar la existencia de recursos internos.
- Dos solicitudes concurrentes no pueden crear el mismo correo, membresía o daily de fecha repetida.
- Una transición de estado inválida no modifica tarea, bloqueo ni actividad.
- Una respuesta de IA sólo referencia elementos del proyecto solicitado.
- Una advertencia de duplicidad no crea la tarea hasta recibir confirmación explícita válida.

---

### Task 1: Runtime foundation and database schema

**Files:**
- Modify: `pom.xml`
- Modify: `src/main/resources/application.properties`
- Create: `src/main/resources/db/migration/V1__create_devsync_schema.sql`
- Create: `src/test/resources/application-test.properties`
- Create: `src/test/java/com/devsync/support/PostgresIntegrationTest.java`
- Test: `src/test/java/com/devsync/DatabaseMigrationIT.java`

**Interfaces:**
- Consumes: existing Spring Boot application entry point.
- Produces: migrated PostgreSQL schema and reusable real-database integration-test base.

- [ ] **Step 1: Write a failing integration test** that boots PostgreSQL with Testcontainers and asserts every MVP table exists after startup.
- [ ] **Step 2: Run `./mvnw -Dtest=DatabaseMigrationIT test`** and verify it fails because Flyway/schema support is absent.
- [ ] **Step 3: Add Flyway, PostgreSQL Testcontainers and test support dependencies**, configure `ddl-auto=validate`, and write `V1__create_devsync_schema.sql` with FK, unique, check and index constraints.
- [ ] **Step 4: Re-run the focused test** and verify it passes against PostgreSQL.
- [ ] **Step 5: Checkpoint:** foundation and migration complete.

### Task 2: Shared HTTP errors, auditing and identity authentication

**Files:**
- Create: `src/main/java/com/devsync/shared/**`
- Create: `src/main/java/com/devsync/identity/**`
- Modify: `src/main/resources/application.properties`
- Test: `src/test/java/com/devsync/identity/AuthApiIT.java`

**Interfaces:**
- Consumes: `users` schema from Task 1.
- Produces: `CurrentUser`, `UserId`, JWT encoder/decoder, `POST /auth/register`, `POST /auth/login`, `GET /auth/me`, and Problem Details responses.

- [ ] **Step 1: Write failing API tests** for registration, lowercase unique email, encoded password, login token, current user, invalid credentials, validation errors and unauthenticated access.
- [ ] **Step 2: Run `./mvnw -Dtest=AuthApiIT test`** and verify endpoint-not-found/security failures.
- [ ] **Step 3: Implement the minimum identity domain, repository, use cases, controller and JWT security configuration** using stateless sessions and environment-backed signing keys.
- [ ] **Step 4: Re-run focused tests**, then refactor only while green.
- [ ] **Step 5: Checkpoint:** identity slice complete.

### Task 3: Administration, projects and memberships

**Files:**
- Create: `src/main/java/com/devsync/project/**`
- Extend: `src/main/java/com/devsync/identity/**`
- Test: `src/test/java/com/devsync/project/ProjectApiIT.java`

**Interfaces:**
- Consumes: authenticated `CurrentUser` and `users`.
- Produces: project CRUD subset, member management, `ProjectAccessPolicy.requireMember/requireLead`, minimal admin user-role endpoints.

- [ ] **Step 1: Write failing tests** for project creation, automatic leader membership, member add/list/remove, assigned-project listing, admin role change, duplicate membership and forbidden access.
- [ ] **Step 2: Run `./mvnw -Dtest=ProjectApiIT test`** and confirm missing behavior causes failures.
- [ ] **Step 3: Implement project and membership entities, repositories, access policy, services and controllers** with optimistic versioning.
- [ ] **Step 4: Re-run focused tests** and verify authorization boundaries and uniqueness behavior.
- [ ] **Step 5: Checkpoint:** project slice complete.

### Task 4: Tasks, activity history and blockers

**Files:**
- Create: `src/main/java/com/devsync/task/**`
- Test: `src/test/java/com/devsync/task/TaskApiIT.java`

**Interfaces:**
- Consumes: `ProjectAccessPolicy` and project members.
- Produces: task creation/list/detail, development metadata, dependencies, assignment, valid state transitions, activity history, block and resolve-block operations.

- [ ] **Step 1: Write failing tests** for task type, acceptance criteria, repository/PR URLs, same-project acyclic dependencies, assignee validation, Kanban listing, each valid transition, rejected invalid transitions, assignment permissions, mandatory blocker reason, mandatory resolution and atomic activity records.
- [ ] **Step 2: Run `./mvnw -Dtest=TaskApiIT test`** and verify failures are due to missing task routes.
- [ ] **Step 3: Implement task aggregate and endpoints** so invariants live in the aggregate/application service rather than controllers.
- [ ] **Step 4: Re-run focused tests**, including unauthorized and cross-project identifiers.
- [ ] **Step 5: Checkpoint:** task and blocker slice complete.

### Task 5: Duplicate detection with explicit confirmation

**Files:**
- Create: `src/main/java/com/devsync/ai/AiAssistant.java`
- Create: `src/main/java/com/devsync/ai/LocalDeterministicAiAssistant.java`
- Extend: `src/main/java/com/devsync/task/**`
- Test: `src/test/java/com/devsync/task/DuplicateTaskApiIT.java`

**Interfaces:**
- Consumes: active tasks in one project.
- Produces: `AiAssistant.findSimilarTasks`, duplicate-review records and a two-step create/confirm contract.

- [ ] **Step 1: Write failing tests** proving high-similarity candidates return an uncreated warning, explicit confirmation creates once, invalid/expired/reused confirmation fails, no-match creates directly, and cross-project tasks are never candidates.
- [ ] **Step 2: Run `./mvnw -Dtest=DuplicateTaskApiIT test`** and confirm the two-step behavior is absent.
- [ ] **Step 3: Implement deterministic token similarity and confirmation persistence** through the `AiAssistant` port, with no remote dependency.
- [ ] **Step 4: Re-run focused tests** and verify user decisions are recorded.
- [ ] **Step 5: Checkpoint:** duplicate-detection slice complete.

### Task 6: Daily updates and summaries

**Files:**
- Create: `src/main/java/com/devsync/daily/**`
- Extend: `src/main/java/com/devsync/ai/**`
- Test: `src/test/java/com/devsync/daily/DailyApiIT.java`

**Interfaces:**
- Consumes: `ProjectAccessPolicy` and `AiAssistant.summarizeDailyUpdates`.
- Produces: daily create/history endpoints and dated summaries with source references.

- [ ] **Step 1: Write failing tests** for one daily per user/project/date, required answers, date filtering, member-only access, consolidated counts/content, source references and empty-day summaries.
- [ ] **Step 2: Run `./mvnw -Dtest=DailyApiIT test`** and confirm routes are missing.
- [ ] **Step 3: Implement daily persistence, endpoints and deterministic summary generation**.
- [ ] **Step 4: Re-run focused tests** and verify isolation by project and date.
- [ ] **Step 5: Checkpoint:** daily slice complete.

### Task 7: Technical decisions and contextual assistant

**Files:**
- Create: `src/main/java/com/devsync/decision/**`
- Extend: `src/main/java/com/devsync/ai/**`
- Test: `src/test/java/com/devsync/decision/DecisionApiIT.java`
- Test: `src/test/java/com/devsync/ai/AssistantApiIT.java`

**Interfaces:**
- Consumes: project tasks, daily updates, decisions and `ProjectAccessPolicy`.
- Produces: decision create/list/detail, contextual-question responses with typed source references, and reboarding summaries for a date interval.

- [ ] **Step 1: Write failing tests** for complete ADR fields, member-only access, contextual answers, stable source identifiers, no-answer behavior, reboarding interval summaries, provider-unavailable fallback and strict cross-project isolation.
- [ ] **Step 2: Run the two focused test classes** and verify missing endpoints cause expected failures.
- [ ] **Step 3: Implement decision module and bounded context retrieval**, passing only authorized records to `AiAssistant.answerQuestion`.
- [ ] **Step 4: Re-run focused tests** and verify all returned sources belong to the selected project.
- [ ] **Step 5: Checkpoint:** knowledge and assistant slice complete.

### Task 8: API contract, seed demo and full verification

**Files:**
- Create: `src/main/java/com/devsync/config/OpenApiConfig.java`
- Create: `src/main/resources/db/migration/V2__seed_demo_data.sql` only if guarded demo seeding is required; otherwise use a profile-specific initializer.
- Create: `README.md`
- Test: `src/test/java/com/devsync/DevSyncJourneyIT.java`

**Interfaces:**
- Consumes: all previous public endpoints.
- Produces: deterministic project indicators, documented local startup, OpenAPI contract and one executable end-to-end demo journey.

- [ ] **Step 1: Write a failing journey test** covering register/login, project/member creation, duplicate review, task blocking/resolution, daily summary, ADR, project indicators, contextual question and reboarding summary.
- [ ] **Step 2: Run `./mvnw -Dtest=DevSyncJourneyIT test`** and correct any incomplete integration boundary.
- [ ] **Step 3: Add OpenAPI metadata, safe demo setup and README commands/configuration** without exposing secrets.
- [ ] **Step 4: Run `./mvnw test`** and require a clean pass; report any Docker-dependent skip by name.
- [ ] **Step 5: Run `./mvnw verify`** and inspect the packaged application startup with required environment variables.
- [ ] **Step 6: Checkpoint:** MVP acceptance journey complete; stop without implementing non-goals.

