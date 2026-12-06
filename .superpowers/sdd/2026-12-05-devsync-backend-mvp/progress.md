# SDD ledger — plan: docs/superpowers/plans/2026-12-05-devsync-backend-mvp.md

Execution mode: native/in-place. The workspace is not a Git repository, so isolation, BASE ranges and commits are unavailable.

Baseline: `mvnw test` failed before implementation because no datasource URL or embedded driver was configured.

Ruling: Use H2 in PostgreSQL compatibility mode for automated tests — Docker is not installed, so Testcontainers cannot run here — cost if wrong: PostgreSQL-specific incompatibilities remain unproven until the suite is run in an environment with Docker/PostgreSQL.

Pre-flight Task 1→2: migrated `users` table feeds identity persistence; compatible.
Pre-flight Task 2→3: `CurrentUser` and users feed project membership; compatible.
Pre-flight Task 3→4: `ProjectAccessPolicy` feeds task authorization; compatible.
Pre-flight Task 4→5: active project tasks feed duplicate detection; compatible.
Pre-flight Task 3/5→6: project access and `AiAssistant` feed dailies; compatible.
Pre-flight Task 3/4/6→7: authorized project records feed bounded context retrieval; compatible.
Pre-flight Tasks 1–7→8: public endpoints feed the acceptance journey; compatible.

Task 1: complete (`DatabaseMigrationIT`: RED missing tables → GREEN 1/1). Flyway migration creates all MVP tables on H2 PostgreSQL mode.

Ruling: Rag_Lumen is a behavioral reference, not a source-code dependency — the systems use incompatible stacks and DevSync has a narrower remote-development domain — cost if wrong: some mature Laravel implementation details must be reimplemented rather than reused directly.

Ruling: Adopt Rag_Lumen's scoped retrieval, deterministic facts, no-mutation assistant, provider ports, fallbacks and task workflow metadata; omit its enterprise HR/legal/client modules and defer document upload/vector ingestion — these do not prove the challenge's core workflow — cost if wrong: the first MVP cannot answer questions from uploaded files until the later RAG ingestion slice.

Task 2: complete (`AuthApiIT`: RED 6/6 blocked by default security → GREEN 6/6). Registration, password hashing, JWT login, current user, validation and stable security problems are implemented.

Task 3: complete (`ProjectApiIT`: RED 6/6 missing routes → GREEN 6/6). Admin roles, project creation, memberships and project-scoped access are implemented.

Task 4: complete (`TaskApiIT`: RED 5/5 missing routes → GREEN 5/5). Software-task metadata, same-project dependencies, controlled status transitions, blockers and atomic activity history are implemented.

Task 5: complete (`DuplicateTaskApiIT`: RED 2/3 because similar tasks were created immediately → GREEN 3/3). Deterministic project-scoped similarity now returns a warning; confirmation tokens expire, are requester-bound and can be used only once.

Task 6: complete (`DailyApiIT`: RED 3/3 missing routes → GREEN 3/3). Daily uniqueness, date filtering, deterministic summaries, blocker counts and source references are implemented.

Task 7: complete (`DecisionApiIT` and `AssistantApiIT`: RED missing routes/context → GREEN 2/2). Decisions and project-scoped contextual retrieval cover tasks, dailies and ADRs, return typed sources, support reboarding intervals and explicitly report insufficient information.

Task 8: complete (`DevSyncJourneyIT`: RED missing indicators → GREEN 1/1). Deterministic task indicators, JWT OpenAPI metadata, executable documentation and a packaged Spring Boot JAR are present.

Final verification: `mvnw verify` completed with BUILD SUCCESS; 28 tests run, 0 failures, 0 errors, 0 skipped. Artifact: `target/DevSync-0.0.1-SNAPSHOT.jar`.

Known environmental gap: PostgreSQL-specific execution remains unproven on this machine because Docker/PostgreSQL is unavailable; automated verification uses H2 PostgreSQL compatibility mode and Flyway schema validation.

Package restructuring: `com.devsync` reorganized into a modular monolith with explicit layers per business capability — `api` (controllers), `application` (use cases), `domain` (entities, enums, cross-module read ports) and `persistence` (Spring Data repositories) — matching the "modular monolith with vertical business modules" approach recorded in the design. `CurrentUser` and `SecurityProblemWriter` moved to `shared.security`, and `SecurityConfig`/`OpenApiConfig` to `config`. Splitting packages required promoting previously package-private types and members to `public`; no behavior, endpoint, schema or contract change. Integration tests mirror the new layout under `src/test/java/com/devsync/<module>/api`. Verification: `mvnw test` — 28 tests run, 0 failures, 0 errors, 0 skipped.

Error centralization: `shared/error` renamed to `shared/exception` and extended with `ErrorCode`, an enum that owns the whole code-status-message relation. The 34 inline `new ApiException(HttpStatus, code, message)` call sites now read `new ApiException(ErrorCode.X)`; `ApiErrorHandler` and `SecurityProblemWriter` also draw from the same catalog, so no error code or message is written outside it. Two pre-existing ambiguities were resolved by splitting them into distinct codes, since one code must mean one thing: `invalid_token` split into `invalid_token` (malformed token) and `user_unavailable` (inactive user); `invalid_task_transition` split into `invalid_task_transition` (disallowed transition) and `task_not_in_progress` (blocking a task that is not in progress). `ErrorCodeTest` asserts that codes and messages stay unique, preventing the drift that produced those collisions. Wire-visible change limited to those two codes; status codes and messages are unchanged.

Demo data: Task 8 Step 3 asked for "safe demo setup" and it had never been implemented — test users existed only inside the integration tests, created at runtime through the API. Implemented as the plan's stated alternative to a Flyway seed migration: `DemoDataInitializer` under the `demo` profile, so it cannot create users in a real environment by accident. Seeds three users (`admin@devsync.local` ADMIN, `lead@devsync.local` LEAD, `developer@devsync.local` DEVELOPER, shared password configurable via `devsync.demo.password`) plus the `DevSync Demo` project with the lead as owner and the developer as member. The seeding is idempotent. `DemoDataInitializerIT` verifies roles, project membership and idempotency against a dedicated in-memory database so the seeded rows cannot reach the shared integration-test database; `DemoDataInitializerDisabledIT` verifies the safety property that without the `demo` profile the initializer bean does not exist and no demo user is created.
