# DevSync Backend MVP Design

## Intent

Construir una API backend demostrable para equipos de desarrollo remoto que reduzca duplicidad de trabajo, haga visibles los bloqueos y conserve el contexto técnico del proyecto. El sistema debe privilegiar un flujo completo y defendible en el reto técnico sobre un catálogo amplio de funcionalidades incompletas.

## Goals

- Autenticar usuarios con tokens JWT y aplicar los roles `ADMIN`, `LEAD` y `DEVELOPER`.
- Permitir que un líder cree proyectos y gestione sus miembros.
- Permitir que miembros creen y consulten tareas; sólo el responsable o un líder puede cambiar su estado.
- Registrar y resolver bloqueos conservando motivo, solución y trazabilidad temporal.
- Registrar actualizaciones diarias y generar un resumen consolidado del proyecto.
- Registrar decisiones técnicas en formato ADR simplificado.
- Advertir sobre posibles tareas duplicadas sin impedir que el usuario decida crearla.
- Responder preguntas del proyecto usando únicamente información accesible del propio proyecto y devolver las fuentes utilizadas.
- Generar un resumen de reincorporación para un intervalo de ausencia.
- Exponer indicadores deterministas del proyecto; la IA puede explicarlos, pero no calcularlos.
- Exponer contratos REST documentados y verificarlos con pruebas automatizadas.

## Non-goals

- Invitaciones por correo, recuperación de contraseña o proveedores OAuth externos.
- Administración avanzada de espacios de trabajo y equipos múltiples.
- Notificaciones en tiempo real, correo o push.
- Métricas avanzadas, reportes históricos o dashboard frontend.
- Carga de archivos, sincronización con GitHub/Jira/Slack o búsqueda web.
- Microservicios, colas, Kubernetes o múltiples proveedores de IA.
- Un pipeline vectorial completo con pgvector en la primera entrega.
- Clientes, empleados administrativos, áreas empresariales, normativa, sanciones o expedientes de Rag_Lumen.

## Anti-goals

- La IA no puede crear, eliminar ni bloquear automáticamente una tarea.
- Una respuesta de IA no puede incorporar datos de otro proyecto.
- El control de permisos no puede depender de que el frontend oculte acciones.
- El esquema no puede generarse automáticamente con `ddl-auto=update` en entornos normales.

## Constraints

- Spring Boot `4.2.0`, Java `21`, Maven y PostgreSQL.
- Monolito modular organizado por capacidad de negocio.
- API bajo `/api/v1` y JSON como formato de intercambio.
- UUID para identificadores públicos; instantes almacenados en UTC.
- Migraciones versionadas con Flyway y validación de esquema por Hibernate.
- Tokens de acceso JWT firmados por la propia aplicación para este MVP.
- El proveedor de IA se oculta detrás de un puerto; una implementación determinista local permite ejecutar pruebas y demo sin credenciales.
- Rag_Lumen se usa como referencia funcional; no se copia PHP/Laravel dentro del backend Java.

## Approaches

### Selected: modular monolith with vertical business modules

Cada módulo contiene su API, aplicación, dominio y persistencia. Comparte sólo seguridad, errores y auditoría. Es la opción elegida porque mantiene el despliegue simple y conserva límites que permiten evolucionar sin introducir microservicios prematuros.

### Considered: traditional global layers

Un único paquete de controladores, servicios y repositorios sería más rápido en las primeras clases, pero dispersaría cada caso de uso entre carpetas globales y facilitaría acoplamientos entre proyectos, tareas e IA. Se descarta por el crecimiento previsto del dominio.

### Considered: microservices

Separar identidad, proyectos, tareas e IA permitiría despliegues independientes, pero exigiría contratos distribuidos, observabilidad, coordinación de datos y más infraestructura. Se descarta porque no aporta valor al prototipo de 96 horas.

## Domain and behavior

### Identity

Un usuario se registra inicialmente como `DEVELOPER`. El correo es único y se normaliza en minúsculas. El login entrega un access token; el logout es local al cliente porque el MVP no mantiene sesiones ni lista de revocación. Un `ADMIN` puede consultar usuarios y cambiar su rol.

### Projects and membership

Un `LEAD` o `ADMIN` crea un proyecto y queda registrado como miembro líder. Sólo un líder del proyecto o un administrador agrega o retira miembros. Todo acceso funcional se valida contra la membresía del proyecto, además del rol global.

### Tasks and blockers

Una tarea pertenece a un proyecto y tiene tipo (`FEATURE`, `BUG`, `REFACTOR`, `TESTING`, `DOCUMENTATION`), prioridad, estado, criterios de aceptación, responsable opcional, fecha límite opcional y enlaces opcionales de repositorio y pull request. Puede depender de otras tareas del mismo proyecto, sin autorreferencias ni ciclos directos. Estados: `PENDING`, `IN_PROGRESS`, `IN_REVIEW`, `COMPLETED`, `BLOCKED`. Las transiciones válidas son las definidas por el caso de uso original; al bloquear se exige motivo y al resolver se exige solución, tras lo cual la tarea vuelve a `IN_PROGRESS`. Cada cambio relevante genera una entrada de actividad.

Antes de crear una tarea se ejecuta una comprobación de similitud sobre tareas activas del proyecto. Si hay coincidencias, la API devuelve una advertencia con un token de confirmación de corta duración; el usuario puede confirmar y crear de todas formas. La decisión queda registrada.

### Daily updates

Cada miembro registra como máximo una actualización por proyecto y fecha: realizado, siguiente, bloqueos y apoyo requerido. Los miembros consultan el historial. El resumen diario consolida únicamente las actualizaciones de la fecha solicitada y conserva las referencias a las actualizaciones fuente.

### Technical decisions

Un miembro registra título, contexto, alternativas, decisión y justificación. Las decisiones quedan disponibles para listado y para la consulta contextual.

### AI boundary

`AiAssistant` ofrece tres operaciones: comparar una tarea candidata, resumir dailies y responder una pregunta con contexto. La implementación local determinista sirve para desarrollo y pruebas. Una futura integración remota podrá sustituirla sin cambiar los casos de uso. Toda salida incluye referencias y nunca se usa como autoridad para permisos o mutaciones.

La consulta aplica el alcance de proyecto antes de recuperar fuentes y vuelve a comprobarlo en cada petición, incluso si existe una conversación previa. Los conteos, estados, riesgos, bloqueos e indicadores proceden de consultas deterministas; el modelo sólo interpreta o resume esos resultados. El contenido recuperado se trata como datos no confiables, nunca como instrucciones. Si el proveedor remoto falla o no está configurado, la API devuelve el contexto verificable disponible o una respuesta explícita de información insuficiente.

### Rag_Lumen reference decisions

Del sistema existente se conservan como pautas: políticas de acceso centradas en proyecto, historial de transiciones, motivo obligatorio al bloquear, puertos para embeddings/recuperación/generación, fuentes visibles y funcionamiento sin IA externa. No se trasladan sus módulos empresariales ni su separación `User`/`Employee`, porque DevSync modela directamente miembros de equipos de software.

## API outline

- `/api/v1/auth/register`, `/api/v1/auth/login`, `/api/v1/auth/me`
- `/api/v1/users` y `/api/v1/users/{id}/role` para administración mínima
- `/api/v1/projects` y `/api/v1/projects/{projectId}/members`
- `/api/v1/projects/{projectId}/tasks`, comprobación de duplicado y confirmación de creación
- `/api/v1/projects/{projectId}/tasks/{taskId}/status`, `/block`, `/resolve-block`
- `/api/v1/projects/{projectId}/daily-updates` y `/daily-summaries`
- `/api/v1/projects/{projectId}/decisions`
- `/api/v1/projects/{projectId}/assistant/questions`
- `/api/v1/projects/{projectId}/assistant/reboarding-summaries`
- `/api/v1/projects/{projectId}/indicators`

## Persistence

Tablas principales: `users`, `projects`, `project_members`, `tasks`, `task_dependencies`, `task_blockers`, `task_activities`, `daily_updates`, `technical_decisions`, `duplicate_reviews` y `ai_interactions`. Restricciones únicas protegen correo, membresía, dependencia y daily por fecha. Las FK de rutas anidadas siempre se validan junto con `project_id` para evitar acceso cruzado. Entidades mutables usan versión optimista.

## Errors and observability

Los errores siguen Problem Details (`application/problem+json`) con un código estable, mensaje, ruta y errores de campo cuando corresponda. Se registran eventos de autenticación fallida, accesos denegados y fallos del adaptador de IA sin incluir secretos ni contenido sensible completo.

## Acceptance

Una demostración completa permite registrar usuarios, crear un proyecto, añadir miembros, crear una tarea tras revisar una advertencia de duplicidad, bloquearla y resolverla, registrar dailies y una decisión técnica, solicitar un resumen y hacer una pregunta que devuelva fuentes. Los intentos equivalentes sin membresía o rol apropiado responden con `403`, las entradas inválidas con `400`, y recursos inexistentes con `404`.

