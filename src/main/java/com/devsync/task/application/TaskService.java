package com.devsync.task.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.project.application.ProjectAccessPolicy;
import com.devsync.project.domain.ProjectDirectory;
import com.devsync.shared.exception.ApiException;
import com.devsync.task.domain.TaskActivityEntity;
import com.devsync.task.domain.TaskBlockerEntity;
import com.devsync.task.domain.TaskContextDirectory;
import com.devsync.task.domain.TaskDependencyEntity;
import com.devsync.task.domain.TaskEntity;
import com.devsync.task.domain.TaskPriority;
import com.devsync.task.domain.TaskStatus;
import com.devsync.task.domain.TaskType;
import com.devsync.task.persistence.TaskActivityRepository;
import com.devsync.task.persistence.TaskBlockerRepository;
import com.devsync.task.persistence.TaskDependencyRepository;
import com.devsync.task.persistence.TaskRepository;
import com.devsync.shared.exception.ErrorCode;

@Service
public class TaskService implements TaskContextDirectory {

    private final TaskRepository tasks;
    private final TaskDependencyRepository dependencies;
    private final TaskBlockerRepository blockers;
    private final TaskActivityRepository activities;
    private final ProjectAccessPolicy access;
    private final ProjectDirectory projects;

    TaskService(TaskRepository tasks, TaskDependencyRepository dependencies,
            TaskBlockerRepository blockers, TaskActivityRepository activities,
            ProjectAccessPolicy access, ProjectDirectory projects) {
        this.tasks = tasks; this.dependencies = dependencies; this.blockers = blockers;
        this.activities = activities; this.access = access; this.projects = projects;
    }

    @Transactional
    public TaskView create(UUID actorId, UUID projectId, TaskCommand command) {
        access.requireMember(projectId, actorId);
        requireProject(projectId);
        validateAssignee(projectId, command.assigneeId());
        List<UUID> dependencyIds = distinct(command.dependencyIds());
        validateDependencies(projectId, dependencyIds);

        TaskEntity task = tasks.save(new TaskEntity(projectId, command.title().strip(), command.description().strip(),
                command.taskType(), command.acceptanceCriteria().strip(), command.priority(), command.assigneeId(),
                command.dueDate(), strip(command.repositoryUrl()), strip(command.pullRequestUrl()), actorId));
        for (UUID dependencyId : dependencyIds) {
            dependencies.save(new TaskDependencyEntity(task.id(), dependencyId));
        }
        activities.save(new TaskActivityEntity(task.id(), actorId, "CREATED", "Task created"));
        return view(task);
    }

    @Transactional(readOnly = true)
    public List<TaskView> list(UUID actorId, UUID projectId) {
        access.requireMember(projectId, actorId);
        requireProject(projectId);
        return tasks.findAllByProjectIdOrderByCreatedAtDesc(projectId).stream().map(this::view).toList();
    }

    @Transactional
    public TaskView changeStatus(UUID actorId, UUID projectId, UUID taskId, TaskStatus next) {
        access.requireMember(projectId, actorId);
        TaskEntity task = requireTask(projectId, taskId);
        requireTaskEditor(actorId, task);
        if (next == TaskStatus.BLOCKED) {
            throw new ApiException(ErrorCode.USE_BLOCK_OPERATION);
        }
        if (next == TaskStatus.COMPLETED && !access.isLead(projectId, actorId)) {
            throw new ApiException(ErrorCode.TASK_COMPLETION_FORBIDDEN);
        }
        if (!allowed(task.status(), next)) {
            throw new ApiException(ErrorCode.INVALID_TASK_TRANSITION);
        }
        TaskStatus previous = task.status();
        task.changeStatus(next);
        activities.save(new TaskActivityEntity(task.id(), actorId, "STATUS_CHANGED", previous + " -> " + next));
        return view(task);
    }

    @Transactional
    public TaskView block(UUID actorId, UUID projectId, UUID taskId, String reason, UUID supportUserId) {
        access.requireMember(projectId, actorId);
        TaskEntity task = requireTask(projectId, taskId);
        requireTaskEditor(actorId, task);
        if (task.status() != TaskStatus.IN_PROGRESS) {
            throw new ApiException(ErrorCode.TASK_NOT_IN_PROGRESS);
        }
        if (supportUserId != null && !access.isMember(projectId, supportUserId)) {
            throw new ApiException(ErrorCode.INVALID_SUPPORT_USER);
        }
        task.changeStatus(TaskStatus.BLOCKED);
        blockers.save(new TaskBlockerEntity(task.id(), reason.strip(), supportUserId, actorId));
        activities.save(new TaskActivityEntity(task.id(), actorId, "BLOCKED", reason.strip()));
        return view(task);
    }

    @Transactional
    public TaskView resolveBlock(UUID actorId, UUID projectId, UUID taskId, String solution) {
        access.requireMember(projectId, actorId);
        TaskEntity task = requireTask(projectId, taskId);
        requireTaskEditor(actorId, task);
        if (task.status() != TaskStatus.BLOCKED) {
            throw new ApiException(ErrorCode.TASK_NOT_BLOCKED);
        }
        TaskBlockerEntity blocker = blockers.findFirstByTaskIdAndResolvedAtIsNullOrderByBlockedAtDesc(taskId)
                .orElseThrow(() -> new ApiException(ErrorCode.OPEN_BLOCKER_NOT_FOUND));
        blocker.resolve(solution.strip(), actorId);
        task.changeStatus(TaskStatus.IN_PROGRESS);
        activities.save(new TaskActivityEntity(task.id(), actorId, "BLOCK_RESOLVED", solution.strip()));
        return view(task);
    }

    @Transactional(readOnly = true)
    public List<ActivityView> activities(UUID actorId, UUID projectId, UUID taskId) {
        access.requireMember(projectId, actorId);
        requireTask(projectId, taskId);
        return activities.findAllByTaskIdOrderByCreatedAtAsc(taskId).stream().map(ActivityView::from).toList();
    }

    @Transactional(readOnly = true)
    public IndicatorView indicators(UUID actorId, UUID projectId) {
        access.requireMember(projectId, actorId);
        List<TaskEntity> projectTasks = tasks.findAllByProjectIdOrderByCreatedAtDesc(projectId);
        Map<TaskStatus, Long> byStatus = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) byStatus.put(status, 0L);
        projectTasks.forEach(task -> byStatus.compute(task.status(), (status, count) -> count + 1));
        long blocked = byStatus.get(TaskStatus.BLOCKED);
        long completed = byStatus.get(TaskStatus.COMPLETED);
        double completionPercentage = projectTasks.isEmpty() ? 0 : (completed * 100.0) / projectTasks.size();
        return new IndicatorView(projectTasks.size(), blocked, completionPercentage, byStatus);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskContext> tasks(UUID projectId) {
        return tasks.findAllByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(task -> new TaskContext(task.id(), task.title(), task.description(), task.status().name(), task.updatedAt()))
                .toList();
    }

    private void validateAssignee(UUID projectId, UUID assigneeId) {
        if (assigneeId != null && !access.isMember(projectId, assigneeId)) {
            throw new ApiException(ErrorCode.INVALID_TASK_ASSIGNEE);
        }
    }

    private void validateDependencies(UUID projectId, List<UUID> ids) {
        if (ids.isEmpty()) return;
        List<TaskEntity> found = tasks.findAllById(ids);
        if (found.size() != ids.size() || found.stream().anyMatch(task -> !task.projectId().equals(projectId))) {
            throw new ApiException(ErrorCode.INVALID_TASK_DEPENDENCY);
        }
    }

    private List<UUID> distinct(List<UUID> ids) {
        if (ids == null) return List.of();
        Set<UUID> unique = new HashSet<>(ids);
        if (unique.size() != ids.size()) {
            throw new ApiException(ErrorCode.DUPLICATE_TASK_DEPENDENCY);
        }
        return List.copyOf(ids);
    }

    private void requireTaskEditor(UUID actorId, TaskEntity task) {
        if (!access.isLead(task.projectId(), actorId) && !actorId.equals(task.assigneeId())) {
            throw new ApiException(ErrorCode.TASK_UPDATE_FORBIDDEN);
        }
    }

    private boolean allowed(TaskStatus current, TaskStatus next) {
        return switch (current) {
            case PENDING -> next == TaskStatus.IN_PROGRESS;
            case IN_PROGRESS -> next == TaskStatus.IN_REVIEW;
            case IN_REVIEW -> next == TaskStatus.IN_PROGRESS || next == TaskStatus.COMPLETED;
            case COMPLETED, BLOCKED -> false;
        };
    }

    private TaskEntity requireTask(UUID projectId, UUID taskId) {
        return tasks.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ApiException(ErrorCode.TASK_NOT_FOUND));
    }

    private void requireProject(UUID projectId) {
        if (!projects.exists(projectId)) {
            throw new ApiException(ErrorCode.PROJECT_NOT_FOUND);
        }
    }

    private TaskView view(TaskEntity task) {
        List<UUID> dependencyIds = dependencies.findAllByTaskId(task.id()).stream()
                .map(TaskDependencyEntity::dependsOnTaskId).toList();
        return new TaskView(task.id(), task.projectId(), task.title(), task.description(), task.taskType(),
                task.acceptanceCriteria(), task.priority(), task.status(), task.assigneeId(), task.dueDate(),
                task.repositoryUrl(), task.pullRequestUrl(), dependencyIds, task.createdAt(), task.updatedAt());
    }

    private String strip(String value) { return value == null ? null : value.strip(); }

    public record TaskCommand(String title, String description, TaskType taskType, String acceptanceCriteria,
            TaskPriority priority, UUID assigneeId, LocalDate dueDate, String repositoryUrl,
            String pullRequestUrl, List<UUID> dependencyIds) {}

    public record TaskView(UUID id, UUID projectId, String title, String description, TaskType taskType,
            String acceptanceCriteria, TaskPriority priority, TaskStatus status, UUID assigneeId,
            LocalDate dueDate, String repositoryUrl, String pullRequestUrl, List<UUID> dependencyIds,
            Instant createdAt, Instant updatedAt) {}

    public record ActivityView(UUID id, UUID actorId, String activityType, String details, Instant createdAt) {
        static ActivityView from(TaskActivityEntity activity) {
            return new ActivityView(activity.id(), activity.actorId(), activity.activityType(), activity.details(), activity.createdAt());
        }
    }
    public record IndicatorView(int totalTasks, long blockedTasks, double completionPercentage, Map<TaskStatus, Long> byStatus) {}
}
