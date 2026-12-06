package com.devsync.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Catálogo único de errores expuestos por la API.
 *
 * <p>Cada código es estable y tiene un único mensaje asociado, de modo que el
 * cliente puede reaccionar al código sin interpretar el texto. La relación
 * código-mensaje-estado vive aquí y no en los casos de uso.
 */
public enum ErrorCode {

    // Identidad y sesión
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "authentication_required",
            "Authentication is required."),
    INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "invalid_token",
            "The access token is invalid."),
    USER_UNAVAILABLE(HttpStatus.UNAUTHORIZED, "user_unavailable",
            "The user is unavailable."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "invalid_credentials",
            "The email or password is incorrect."),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "email_already_registered",
            "The email is already registered."),
    ADMIN_REQUIRED(HttpStatus.FORBIDDEN, "admin_required",
            "Administrator access is required."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "user_not_found",
            "The user was not found."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "access_denied",
            "You do not have access to this resource."),

    // Proyectos y membresía
    PROJECT_CREATION_FORBIDDEN(HttpStatus.FORBIDDEN, "project_creation_forbidden",
            "Only a lead or administrator can create a project."),
    PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "project_not_found",
            "The project was not found."),
    PROJECT_ACCESS_DENIED(HttpStatus.FORBIDDEN, "project_access_denied",
            "You do not have access to this project."),
    MEMBERSHIP_ALREADY_EXISTS(HttpStatus.CONFLICT, "membership_already_exists",
            "The user already belongs to this project."),
    MEMBERSHIP_NOT_FOUND(HttpStatus.NOT_FOUND, "membership_not_found",
            "The project membership was not found."),
    LAST_PROJECT_LEAD(HttpStatus.CONFLICT, "last_project_lead",
            "A project must keep at least one lead."),

    // Tareas
    TASK_NOT_FOUND(HttpStatus.NOT_FOUND, "task_not_found",
            "The task was not found."),
    TASK_NOT_BLOCKED(HttpStatus.UNPROCESSABLE_CONTENT, "task_not_blocked",
            "The task is not blocked."),
    TASK_NOT_IN_PROGRESS(HttpStatus.UNPROCESSABLE_CONTENT, "task_not_in_progress",
            "Only an in-progress task can be blocked."),
    INVALID_TASK_TRANSITION(HttpStatus.UNPROCESSABLE_CONTENT, "invalid_task_transition",
            "The task status transition is not allowed."),
    USE_BLOCK_OPERATION(HttpStatus.BAD_REQUEST, "use_block_operation",
            "Use the block operation with a reason."),
    TASK_UPDATE_FORBIDDEN(HttpStatus.FORBIDDEN, "task_update_forbidden",
            "Only the assignee or a project lead can update this task."),
    TASK_COMPLETION_FORBIDDEN(HttpStatus.FORBIDDEN, "task_completion_forbidden",
            "Only a project lead can complete a task."),
    INVALID_TASK_ASSIGNEE(HttpStatus.BAD_REQUEST, "invalid_task_assignee",
            "The assignee must belong to the project."),
    INVALID_TASK_DEPENDENCY(HttpStatus.BAD_REQUEST, "invalid_task_dependency",
            "Every dependency must belong to the same project."),
    DUPLICATE_TASK_DEPENDENCY(HttpStatus.BAD_REQUEST, "duplicate_task_dependency",
            "Dependencies cannot be repeated."),
    INVALID_SUPPORT_USER(HttpStatus.BAD_REQUEST, "invalid_support_user",
            "The support user must belong to the project."),
    OPEN_BLOCKER_NOT_FOUND(HttpStatus.CONFLICT, "open_blocker_not_found",
            "The active blocker was not found."),

    // Revisión de duplicados
    DUPLICATE_REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "duplicate_review_not_found",
            "The duplicate review was not found."),
    DUPLICATE_REVIEW_FORBIDDEN(HttpStatus.FORBIDDEN, "duplicate_review_forbidden",
            "Only the requester can confirm this review."),
    DUPLICATE_REVIEW_ALREADY_USED(HttpStatus.CONFLICT, "duplicate_review_already_used",
            "The duplicate review was already used."),
    DUPLICATE_REVIEW_EXPIRED(HttpStatus.GONE, "duplicate_review_expired",
            "The duplicate review has expired."),

    // Actualizaciones diarias
    DAILY_ALREADY_EXISTS(HttpStatus.CONFLICT, "daily_already_exists",
            "A daily update already exists for this date."),

    // Decisiones técnicas
    DECISION_NOT_FOUND(HttpStatus.NOT_FOUND, "decision_not_found",
            "The decision was not found."),

    // Asistente
    INVALID_DATE_RANGE(HttpStatus.BAD_REQUEST, "invalid_date_range",
            "The end date must not precede the start date."),

    // Fallos de validación y de integridad
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "validation_failed",
            "One or more fields are invalid."),
    DATA_CONFLICT(HttpStatus.CONFLICT, "data_conflict",
            "The requested change conflicts with existing data.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    ErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    public String message() {
        return message;
    }
}
