# DevSync · Backend

API REST de **DevSync**, la herramienta de coordinación para equipos de desarrollo remoto: proyectos, membresías, tareas con dependencias y bloqueos, reportes diarios, decisiones técnicas, indicadores deterministas y un asistente contextual que responde **con fuentes**.

Este repositorio contiene **solo el backend**. La interfaz web que lo consume está en [`devsyncfront`](https://github.com/Sung-jinwo/devsyncfront) (Next.js 16 + React 19), que llama a esta API **desde su servidor**: el navegador nunca habla con Spring Boot.

| | |
| --- | --- |
| **Stack** | Java 21 · Spring Boot 4.2 (Web MVC) · Spring Security 7 · Spring Data JPA · Flyway · PostgreSQL |
| **Documentación API** | OpenAPI 3 en `/v3/api-docs` · Swagger UI en `/swagger-ui.html` |
| **Formato de errores** | Problem Details (`application/problem+json`) con un `code` estable |
| **Pruebas** | JUnit 5 + MockMvc + AssertJ · 16 clases (`*Test`, `*IT`) |
| **IA** | Puerto `AiAssistant` con adaptador local determinista por defecto y adaptador semántico opcional (embeddings + LLM) activable por configuración |

---

## Qué hace este proyecto

DevSync responde a tres preguntas que un equipo remoto suele tener siempre:

1. **¿En qué está el proyecto?** → proyectos, tareas por estado, dependencias, indicadores y actividad.
2. **¿Qué está parado y por qué?** → bloqueos con motivo, persona de apoyo, solución y trazabilidad temporal.
3. **¿Qué quedó en contexto?** → dailies, decisiones técnicas (ADR) y un asistente que responde con las fuentes usadas.

### Capacidades

- **Identidad y sesión** — registro, inicio de sesión con JWT (`Bearer`), consulta del usuario actual y administración de roles globales.
- **Proyectos y membresía** — creación de proyectos, listado de los proyectos del usuario, alta y baja de miembros con rol dentro del proyecto (`LEAD` / `MEMBER`).
- **Tareas** — creación con tipo, prioridad, criterios de aceptación, responsable, fecha límite, repositorio, pull request y dependencias; cambio de estado; **bloqueo y resolución**; historial de **actividad**; **detección de duplicados** con confirmación explícita.
- **Dailies** — un reporte diario por usuario, proyecto y fecha, con **resumen consolidado** del día y sus fuentes.
- **Decisiones técnicas** — registro tipo ADR (contexto, alternativas, decisión, justificación) de solo lectura tras crearse.
- **Indicadores** — métricas calculadas en base de datos: total de tareas, bloqueadas, porcentaje de completitud y reparto por estado.
- **Asistente contextual** — respuesta a preguntas sobre el proyecto usando **solo** información a la que el usuario tiene acceso, con las **fuentes** utilizadas, y resumen de **reincorporación** (*reboarding*) para un rango de fechas.

---

## Arquitectura

### Monolito modular por capacidad

El código se organiza por **capacidad de negocio** (módulos), y dentro de cada módulo por cuatro capas. Los módulos se comunican mediante **puertos** propios (`*Directory`), no con acceso directo a la tabla de otro módulo.

```
com.devsync
├── config/          OpenAPI, cadena de seguridad y siembra del perfil `demo`
├── shared/
│   ├── exception/   Catálogo de errores, excepción de API y Problem Details
│   └── security/    Autorización del usuario actual y respuestas 401/403
├── identity/        Usuarios, roles y tokens
├── project/         Proyectos, membresía y política de acceso
├── task/            Tareas, dependencias, bloqueos, actividad y duplicados
├── daily/           Actualizaciones diarias y resúmenes
├── decision/        Decisiones técnicas (ADR)
└── ai/              Puerto del asistente, adaptador determinista y adaptador semántico opcional
```

| Capa | Contenido |
| --- | --- |
| `api` | Controladores REST y contratos de entrada/salida (`record` de request). |
| `application` | Casos de uso, políticas de acceso y orquestación de transacciones. |
| `domain` | Entidades, enums y **puertos** de lectura entre módulos (`ProjectDirectory`, `TaskContextDirectory`, `DailyContextDirectory`, `DecisionContextDirectory`, `UserDirectory`, `AiAssistant`). |
| `persistence` | Repositorios JPA de cada módulo. |

### Flujo de una petición

```
Cliente  ──▶  SecurityFilterChain   (JWT Bearer → Authentication con ROLE_*)
                    │
                    ▼
             Controller (api)        @Valid sobre los records de entrada
                    │
                    ▼
             Service (application)    políticas: ProjectAccessPolicy, reglas de rol
                    │
                    ▼
             Puertos (domain)  ──▶  Repositorios (persistence)  ──▶  PostgreSQL
                    │
                    ▼
             ApiErrorHandler  ──▶  application/problem+json  { code, detail, fieldErrors }
```

- **Autenticación**: `Authorization: Bearer <token>` contra un JWT firmado con HMAC-SHA256. La claim `role` se convierte en autoridad `ROLE_<ROL>`. La sesión es **stateless** (sin cookies de servidor).
- **Autorización**: primero por rol global (`ADMIN` / `LEAD` / `DEVELOPER`), después por **membresía** del proyecto y política del caso de uso. Un `ADMIN` tiene acceso a todo.
- **Puertos**: `TaskService` no consulta la tabla de decisiones ni la de dailies; pide contexto a `DecisionContextDirectory` / `DailyContextDirectory`. Eso permite sustituir la persistencia o añadir otro proveedor sin tocar los casos de uso.
- **IA**: `AiAssistant` es una interfaz con dos adaptadores. `LocalDeterministicAiAssistant` es el valor por defecto: retrieval léxico, sin red ni credenciales. `OpenAiSemanticAiAssistant` se activa con `AI_PROVIDER=openai`, rankea el contexto ya autorizado por similitud coseno de embeddings y redacta la respuesta con un LLM; ante cualquier fallo del proveedor delega en el determinista. La detección de duplicados y el resumen de dailies siguen siendo deterministas en ambos casos.

### Esquema de base de datos

Flyway es la **única** fuente del esquema (`ddl-auto=validate`: Hibernate verifica, no modifica).

| Tabla | Contenido |
| --- | --- |
| `users` | Correo, hash de contraseña, nombre visible, rol, activo, versión. |
| `projects` | Nombre, descripción, archivado, creador. |
| `project_members` | Membresía `(proyecto, usuario)` con rol `LEAD` / `MEMBER` y fecha de alta. |
| `tasks` | Tipo, estado, prioridad, responsable, fecha límite, URLs, criterios de aceptación. |
| `task_dependencies` | Dependencias entre tareas del mismo proyecto (sin autorreferencias ni duplicados). |
| `task_blockers` | Motivo, apoyo, quién bloqueó, cuándo y cómo se resolvió. |
| `task_activities` | Historial append-only de la tarea (actor, tipo, detalle, fecha). |
| `daily_updates` | Único por `(proyecto, usuario, fecha)` con lo realizado, lo siguiente, bloqueos y apoyo. |
| `technical_decisions` | Decisión ADR completa. |
| `duplicate_reviews` | Token de confirmación, payload candidato, caducidad y tarea creada. |
| `ai_interactions` | Preguntas, respuestas y referencias usadas por el asistente. |

Restricciones de integridad en base de datos: `check` de enums (`role`, `membership_role`, `task_type`, `priority`, `status`), `unique` de correo, membresía y daily, y `on delete cascade` en las dependencias de proyecto.

---

## API REST

Todas las rutas viven bajo `/api/v1` y usan UUID públicos. Salvo `register` y `login`, **todas** exigen `Authorization: Bearer <token>`.

### Identidad

| Método | Ruta | Descripción |
| --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Crea un usuario (`DEVELOPER`) y devuelve su perfil. |
| `POST` | `/api/v1/auth/login` | Devuelve `{ accessToken, tokenType, expiresAt, user }`. |
| `GET` | `/api/v1/auth/me` | Usuario del token actual. |
| `GET` | `/api/v1/users` | Listado de usuarios (**solo `ADMIN`**). |
| `PATCH` | `/api/v1/users/{userId}/role` | Cambia el rol global (**solo `ADMIN`**). |

### Proyectos y membresía

| Método | Ruta | Descripción |
| --- | --- | --- |
| `POST` | `/api/v1/projects` | Crea un proyecto (`LEAD` o `ADMIN`); el creador queda como `LEAD`. |
| `GET` | `/api/v1/projects` | Proyectos del usuario actual. |
| `POST` | `/api/v1/projects/{projectId}/members` | Añade un miembro con rol en el proyecto. |
| `GET` | `/api/v1/projects/{projectId}/members` | Miembros del proyecto. |
| `DELETE` | `/api/v1/projects/{projectId}/members/{userId}` | Retira a un miembro. |

### Tareas

| Método | Ruta | Descripción |
| --- | --- | --- |
| `POST` | `/api/v1/projects/{projectId}/tasks` | Crea una tarea. Si hay similitud devuelve **`202`** con el aviso de duplicado. |
| `POST` | `/api/v1/projects/{projectId}/tasks/duplicate-reviews/{token}/confirm` | Confirma el duplicado y crea la tarea. |
| `GET` | `/api/v1/projects/{projectId}/tasks` | Tareas del proyecto. |
| `PATCH` | `/api/v1/projects/{projectId}/tasks/{taskId}/status` | Cambio de estado. |
| `POST` | `/api/v1/projects/{projectId}/tasks/{taskId}/block` | Bloquea la tarea (motivo obligatorio). |
| `POST` | `/api/v1/projects/{projectId}/tasks/{taskId}/resolve-block` | Resuelve el bloqueo. |
| `GET` | `/api/v1/projects/{projectId}/tasks/{taskId}/activities` | Historial de actividad. |
| `GET` | `/api/v1/projects/{projectId}/indicators` | Indicadores deterministas del proyecto. |

### Dailies, decisiones y asistente

| Método | Ruta | Descripción |
| --- | --- | --- |
| `POST` | `/api/v1/projects/{projectId}/daily-updates` | Registra el daily del día. |
| `GET` | `/api/v1/projects/{projectId}/daily-updates?date=` | Dailies del proyecto (opcionalmente de una fecha). |
| `GET` | `/api/v1/projects/{projectId}/daily-summaries?date=` | Resumen del día con sus fuentes. |
| `POST` | `/api/v1/projects/{projectId}/decisions` | Crea una decisión técnica. |
| `GET` | `/api/v1/projects/{projectId}/decisions` | Decisiones del proyecto. |
| `GET` | `/api/v1/projects/{projectId}/decisions/{id}` | Una decisión concreta. |
| `POST` | `/api/v1/projects/{projectId}/assistant/questions` | Pregunta contextual; devuelve respuesta y fuentes. |
| `GET` | `/api/v1/projects/{projectId}/assistant/reboarding-summaries?from=&to=` | Resumen de reincorporación del intervalo. |

---

## Roles y permisos

| Rol | Puede |
| --- | --- |
| `ADMIN` | Todo lo de `LEAD`, además de listar usuarios y cambiar roles globales. |
| `LEAD` | Crear proyectos, gestionar los miembros de sus proyectos y **completar** cualquier tarea de ellos. |
| `DEVELOPER` | Crear y consultar tareas, dailies y decisiones dentro de los proyectos donde es miembro. |

La **membresía** dentro de un proyecto (`LEAD` o `MEMBER`) es independiente del rol global: un `LEAD` global puede no ser miembro de un proyecto concreto.

Reglas que la API aplica y el frontend refleja:

- Solo el **responsable** o un **líder del proyecto** pueden cambiar el estado de una tarea; solo un **líder** puede completarla.
- Bloquear solo es posible desde `IN_PROGRESS`; resolver el bloqueo devuelve la tarea a `IN_PROGRESS`.
- Un proyecto siempre conserva **al menos un líder** (`last_project_lead`).
- El responsable, la persona de apoyo y las dependencias deben pertenecer al proyecto.

---

## Reglas de negocio

**Ciclo de vida de una tarea**

```
PENDING ──▶ IN_PROGRESS ──▶ IN_REVIEW ──▶ COMPLETED
                 ▲               │
                 └── resolve-block│ (vuelve a IN_PROGRESS)
                                 └── IN_REVIEW ──▶ IN_PROGRESS (devolver a curso)
```

`COMPLETED` y `BLOCKED` no tienen transición directa a otro estado.

**Detección de duplicados.** Al crear una tarea, el título se normaliza (sin acentos, sin puntuación, minúsculas) y se compara con los títulos del proyecto mediante **Jaccard** sobre los tokens. Solo se comparan las tareas **no completadas**. Con similitud ≥ **0,50** la API responde `202` con:

```json
{
  "code": "possible_duplicate",
  "confirmationToken": "…",
  "expiresAt": "2026-12-06T20:00:00Z",
  "similarTasks": [{ "id": "…", "title": "…", "score": 0.72 }]
}
```

El token caduca en **15 minutos** y solo puede confirmarlo quien solicitó la revisión. El cliente decide: confirma el token (y la tarea se crea) o no. **Nunca se bloquea la creación.**

**Dailies.** Un solo daily por `(proyecto, usuario, fecha)`: un segundo intento devuelve `409 daily_already_exists`.

**Decisiones técnicas.** Se crean y se leen; no hay edición ni borrado en la API.

**Indicadores.** `totalTasks`, `blockedTasks`, `completionPercentage` y `byStatus` se calculan **desde la base de datos**: la IA puede explicarlos, nunca calcularlos.

---

## Errores

Todos los errores se declaran en un único sitio, `shared/exception/ErrorCode`, que asocia **código estable**, **estado HTTP** y **mensaje**:

```java
throw new ApiException(ErrorCode.TASK_NOT_FOUND);
```

`ApiErrorHandler` lo traduce a Problem Details (`application/problem+json`):

```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "The task was not found.",
  "code": "task_not_found",
  "path": "/api/v1/projects/…/tasks/…"
}
```

En errores de validación se añade además `fieldErrors`, un mapa `campo → mensaje`.

Un código tiene **un único mensaje y una única aceptación**, así que el cliente reacciona al `code` sin interpretar el texto. `ErrorCodeTest` verifica esa unicidad.

Catálogo por área: identidad (`authentication_required`, `invalid_credentials`, `email_already_registered`, `admin_required`…), proyectos (`project_creation_forbidden`, `project_access_denied`, `last_project_lead`…), tareas (`invalid_task_transition`, `task_completion_forbidden`, `task_update_forbidden`, `open_blocker_not_found`…), duplicados (`duplicate_review_expired`, `duplicate_review_already_used`…), dailies (`daily_already_exists`), decisiones (`decision_not_found`) y asistente (`invalid_date_range`).

---

## Puesta en marcha

### Requisitos

- Java 21+
- PostgreSQL 15 o posterior
- (Opcional) Docker, si se quiere ejecutar la suite contra PostgreSQL real en lugar de H2

### Configuración

Todas las variables tienen valor por defecto, así que la API arranca sin configurar nada:

| Variable | Valor por defecto | Descripción |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/devsync` | URL de la base de datos. |
| `DB_USERNAME` | `postgres` | Usuario de la base de datos. |
| `DB_PASSWORD` | `admin` | Contraseña de la base de datos. |
| `JWT_SECRET` | clave local incluida | Clave HMAC; **debe tener al menos 32 bytes** (si no, la app no arranca). |
| `JWT_ISSUER` | `devsync` | Emisor del JWT. |
| `JWT_TTL` | `PT8H` | Vigencia del token. |
| `devsync.demo.password` | `DevSync12345!` | Contraseña de la siembra del perfil `demo`. |
| `AI_PROVIDER` | `local` | `local` (retrieval léxico, sin red) u `openai` (embeddings + LLM). |
| `AI_BASE_URL` | `https://api.openai.com/v1` | Endpoint compatible con la API de OpenAI. |
| `AI_API_KEY` | vacío | Clave del proveedor. Sin clave, `openai` degrada al adaptador determinista. |
| `AI_EMBEDDING_MODEL` | `text-embedding-3-small` | Modelo de embeddings para el ranking. |
| `AI_CHAT_MODEL` | `gpt-4o-mini` | Modelo que redacta la respuesta. |
| `AI_TOP_K` | `5` | Número máximo de fuentes tras el ranking. |
| `AI_MIN_SCORE` | `0.2` | Similitud coseno mínima para considerar una fuente. |
| `AI_MAX_CONTEXT_ITEMS` | `100` | Tope de items de contexto enviados al proveedor. |

> En producción: `JWT_SECRET` propio de 32+ bytes, `secure` en la configuración de despliegue y base de datos con credenciales gestionadas.

### Crear la base de datos

```sql
create database devsync;
```

Flyway aplica `src/main/resources/db/migration/V1__create_devsync_schema.sql` al arrancar; Hibernate solo valida (`ddl-auto=validate`).

### Ejecutar

```powershell
.\mvnw.cmd spring-boot:run
```

- API: `http://localhost:8080/api/v1`
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Contrato OpenAPI: <http://localhost:8080/v3/api-docs>

### Perfil `demo` (datos de prueba)

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

Siembra **de forma idempotente** tres usuarios, un proyecto y su contexto listo para usar el asistente:

| Correo | Rol | Puede |
| --- | --- | --- |
| `admin@devsync.local` | `ADMIN` | Listar usuarios y cambiar roles globales. |
| `lead@devsync.local` | `LEAD` | Crear proyectos, gestionar miembros y completar tareas. |
| `developer@devsync.local` | `DEVELOPER` | Crear tareas, dailies y decisiones como miembro del proyecto. |

Contraseña para los tres: `DevSync12345!` (configurable con `devsync.demo.password`). El proyecto `DevSync Demo` ya incluye al líder y al desarrollador como miembros, además de:

- **3 decisiones**: base de datos (PostgreSQL), autenticación (JWT) y despliegue (Railway).
- **5 tareas** con un estado cada una: `PENDING`, `IN_PROGRESS`, `BLOCKED`, `IN_REVIEW` y `COMPLETED`.
- **2 dailies** (líder y desarrollador) con bloqueo y apoyo.

Con ese contexto, el asistente responde sin cargar nada a mano. Ejemplos que funcionan con el adaptador determinista:

```text
¿qué base de datos usamos?     → cita la decisión de PostgreSQL
¿qué bloqueo hay?              → cita el daily con bloqueo
```

El matcher léxico exige palabras literales (singular y plural se consideran distintas), así que usa los términos que aparecen en el texto de los registros.

> El perfil `demo` **no** se activa por defecto, así que no puede crear usuarios en un entorno real por accidente.

### Asistente semántico opcional

Sin configuración, el asistente usa el adaptador determinista (sin red ni credenciales). Para usar embeddings + LLM basta con definir en el entorno:

```text
AI_PROVIDER=openai
AI_API_KEY=sk-...
```

`AI_BASE_URL` permite apuntar a cualquier API compatible con OpenAI. Si el proveedor falla (clave inválida, timeout, respuesta malformada), la petición **no** devuelve 500: se responde con el adaptador determinista y se registra un `WARN`.

### Obtener un token

```powershell
curl.exe -X POST http://localhost:8080/api/v1/auth/login `
  -H "Content-Type: application/json" `
  -d '{"email":"lead@devsync.local","password":"DevSync12345!"}'
```

```powershell
curl.exe http://localhost:8080/api/v1/projects `
  -H "Authorization: Bearer <accessToken>"
```

---

## Pruebas

```powershell
.\mvnw.cmd test      # unitarias + integración
.\mvnw.cmd verify    # ciclo completo
```

| Tipo | Clases | Qué cubren |
| --- | --- | --- |
| Unitarias | `ErrorCodeTest` | Unicidad de código, mensaje y estado de cada error. |
| Integración API | `AuthApiIT`, `ProjectApiIT`, `TaskApiIT`, `DuplicateTaskApiIT`, `DailyApiIT`, `DecisionApiIT`, `AssistantApiIT` | Contratos REST, permisos y reglas de cada capacidad. |
| Integración transversal | `DevSyncJourneyIT` | Recorrido completo: registro → login → proyecto → tarea → indicadores → OpenAPI. |
| Esquema | `DatabaseMigrationIT` | Que Flyway crea todas las tablas del MVP. |
| Datos demo | `DemoDataInitializerIT`, `DemoDataInitializerDisabledIT` | Que la siembra de usuarios y contexto es idempotente, que el asistente responde y que **no** ocurre sin el perfil `demo`. |
| Asistente semántico | `OpenAiSemanticAiAssistantTest`, `OpenAiProviderWiringIT` | Ranking por similitud, citación de fuentes, degradación ante fallos del proveedor y selección del adaptador con `AI_PROVIDER=openai`. |

Las pruebas usan **H2 en modo compatible con PostgreSQL** (`MODE=PostgreSQL`) porque el entorno de desarrollo no tiene Docker. Antes de producción conviene ejecutar la migración y la suite contra **PostgreSQL real**.

---

## Estructura del proyecto

```text
src/
├─ main/java/com/devsync/
│  ├─ DevSyncApplication.java
│  ├─ config/         OpenApiConfig, SecurityConfig, DemoDataInitializer
│  ├─ shared/
│  │  ├─ exception/   ErrorCode, ApiException, ApiErrorHandler
│  │  └─ security/    CurrentUser, SecurityProblemWriter
│  ├─ identity/       AuthController, UserAdminController, AuthService,
│  │                  TokenService, UserEntity, UserRepository
│  ├─ project/        ProjectController, ProjectService, ProjectAccessPolicy,
│  │                  ProjectEntity, ProjectMemberEntity
│  ├─ task/           TaskController, IndicatorController, TaskService,
│  │                  DuplicateTaskService, entidades y repositorios
│  ├─ daily/          DailyController, DailyService, DailyUpdateEntity
│  ├─ decision/       DecisionController, DecisionService, TechnicalDecisionEntity
│  └─ ai/             AssistantController, AssistantService, AiAssistant,
│                     LocalDeterministicAiAssistant
├─ main/resources/
│  ├─ application.properties
│  └─ db/migration/V1__create_devsync_schema.sql
└─ test/java/com/devsync/   misma división, con MockMvc

docs/
├─ superpowers/specs/   especificación del MVP
├─ superpowers/plans/   plan de implementación
└─ reference/           notas de adopción (Rag_Lumen)
```

---

## Documentación adicional

- **OpenAPI en vivo**: <http://localhost:8080/v3/api-docs> · Swagger UI: <http://localhost:8080/swagger-ui.html>
- `docs/superpowers/specs/2026-12-05-devsync-backend-mvp-design.md` — objetivos y decisiones de diseño del MVP.
- `docs/superpowers/plans/2026-12-05-devsync-backend-mvp.md` — plan de implementación por pasos.
- `docs/reference/rag-lumen-adoption.md` — qué se adoptó y qué se descartó del sistema de referencia.

---

## Limitaciones conocidas

- **No hay endpoints de edición o borrado** de proyectos y tareas (solo estado, bloqueo y resolución), ni de decisiones técnicas. La API es de un MVP de solo lectura para esos recursos.
- **El asistente determinista no usa un modelo**: por defecto responde combinando el contexto real y devuelve las fuentes, con un matcher léxico sin stemming. Para respuestas redactadas hay que activar `AI_PROVIDER=openai`; sin clave o ante un fallo del proveedor se degrada al determinista.
- **No hay endpoint de detalle** de proyecto o de tarea: se obtiene la lista y se busca el registro.
- **Las pruebas corren sobre H2**, no sobre PostgreSQL real, por falta de Docker en el entorno de desarrollo.
- **Sin CI**: la suite se ejecuta localmente.
- El **directorio de usuarios** (`/api/v1/users`) es exclusivo de `ADMIN`, así que un `LEAD` no puede resolver nombres de terceros desde la API.

---

## Frontend relacionado

[`github.com/Sung-jinwo/devsyncfront`](https://github.com/Sung-jinwo/devsyncfront) — Next.js 16 (App Router), React 19 y Tailwind CSS 4. Consume esta API desde el servidor (Server Components, Server Actions y Route Handlers) y guarda el JWT en una cookie **HttpOnly**, por lo que no necesita CORS.

---

## Licencia

Proyecto privado. Todos los derechos reservados.
