package com.devsync.task.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import com.devsync.ai.domain.AiAssistant;
import com.devsync.ai.domain.AiAssistant.SimilarTask;
import com.devsync.ai.domain.AiAssistant.TaskCandidate;
import com.devsync.project.application.ProjectAccessPolicy;
import com.devsync.shared.exception.ApiException;
import com.devsync.task.domain.DuplicateReviewEntity;
import com.devsync.task.domain.TaskStatus;
import com.devsync.task.persistence.DuplicateReviewRepository;
import com.devsync.task.persistence.TaskRepository;
import com.devsync.shared.exception.ErrorCode;

@Service
public class DuplicateTaskService {

    private final TaskService taskService;
    private final TaskRepository tasks;
    private final DuplicateReviewRepository reviews;
    private final ProjectAccessPolicy access;
    private final AiAssistant assistant;
    private final ObjectMapper objectMapper;

    DuplicateTaskService(TaskService taskService, TaskRepository tasks, DuplicateReviewRepository reviews,
            ProjectAccessPolicy access, AiAssistant assistant, ObjectMapper objectMapper) {
        this.taskService = taskService;
        this.tasks = tasks;
        this.reviews = reviews;
        this.access = access;
        this.assistant = assistant;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CreationResult createOrWarn(UUID actorId, UUID projectId, TaskService.TaskCommand command) {
        access.requireMember(projectId, actorId);
        List<TaskCandidate> candidates = tasks.findAllByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .filter(task -> task.status() != TaskStatus.COMPLETED)
                .map(task -> new TaskCandidate(task.id(), task.title()))
                .toList();
        List<SimilarTask> similar = assistant.findSimilarTasks(command.title(), candidates);
        if (similar.isEmpty()) {
            return new CreationResult(HttpStatus.CREATED, taskService.create(actorId, projectId, command));
        }

        String token = UUID.randomUUID().toString();
        reviews.save(new DuplicateReviewEntity(projectId, actorId, serialize(command), token));
        return new CreationResult(HttpStatus.ACCEPTED,
                new DuplicateWarning("possible_duplicate", token, Instant.now().plusSeconds(900), similar));
    }

    @Transactional
    public TaskService.TaskView confirm(UUID actorId, UUID projectId, String token) {
        access.requireMember(projectId, actorId);
        DuplicateReviewEntity review = reviews.findByConfirmationToken(token)
                .filter(candidate -> candidate.projectId().equals(projectId))
                .orElseThrow(() -> new ApiException(ErrorCode.DUPLICATE_REVIEW_NOT_FOUND));
        if (!review.requestedBy().equals(actorId)) {
            throw new ApiException(ErrorCode.DUPLICATE_REVIEW_FORBIDDEN);
        }
        if (review.used()) {
            throw new ApiException(ErrorCode.DUPLICATE_REVIEW_ALREADY_USED);
        }
        if (!review.expiresAt().isAfter(Instant.now())) {
            throw new ApiException(ErrorCode.DUPLICATE_REVIEW_EXPIRED);
        }
        TaskService.TaskView created = taskService.create(actorId, projectId, deserialize(review.candidatePayload()));
        review.confirm(created.id());
        return created;
    }

    private String serialize(TaskService.TaskCommand command) {
        try {
            return objectMapper.writeValueAsString(command);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not persist the duplicate review payload.", exception);
        }
    }

    private TaskService.TaskCommand deserialize(String payload) {
        try {
            return objectMapper.readValue(payload, TaskService.TaskCommand.class);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not restore the duplicate review payload.", exception);
        }
    }

    public record CreationResult(HttpStatus status, Object body) {}
    public record DuplicateWarning(String code, String confirmationToken, Instant expiresAt, List<SimilarTask> similarTasks) {}
}
