# Rag_Lumen adoption notes

Rag_Lumen at `C:\laragon\www\Rag_Lumen` is an existing Laravel system used as a behavioral reference for DevSync's Spring Boot backend.

## Adopt

- Authorize both the route and the scoped record; never rely on role alone.
- Scope retrieval before vector or lexical search and revalidate access when a saved conversation is reopened.
- Keep database counts, task states, blockers and productivity indicators deterministic.
- Let the assistant prepare or explain information, never mutate records directly.
- Return sources with assistant answers and treat retrieved content as untrusted data.
- Hide embedding, vector-store and answer-generation providers behind ports.
- Keep a local/no-provider fallback so demos and tests do not require paid credentials.
- Record task transition history and require a reason when entering a blocked state.
- Model software-task metadata: type, acceptance criteria, repository, pull request and dependencies.

## Do not adopt in this MVP

- Laravel, Blade, Spatie, MySQL-specific vector storage or PHP implementation code.
- Clients, employees, areas, regulations, sanctions, payroll-style records or enterprise documents.
- Configurable per-project workflow states, evidence approval and notifications; DevSync starts with the fixed challenge workflow.
- File ingestion and background document parsing. The assistant initially retrieves tasks, dailies and ADRs through the same future-compatible port.
