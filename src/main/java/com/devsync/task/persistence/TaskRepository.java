package com.devsync.task.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.devsync.task.domain.TaskEntity;

public interface TaskRepository extends JpaRepository<TaskEntity, UUID> {
    List<TaskEntity> findAllByProjectIdOrderByCreatedAtDesc(UUID projectId);
    Optional<TaskEntity> findByIdAndProjectId(UUID id, UUID projectId);
}
