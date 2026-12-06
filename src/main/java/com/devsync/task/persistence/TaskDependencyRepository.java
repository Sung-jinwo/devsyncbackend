package com.devsync.task.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.devsync.task.domain.TaskDependencyEntity;

public interface TaskDependencyRepository extends JpaRepository<TaskDependencyEntity, UUID> {
    List<TaskDependencyEntity> findAllByTaskId(UUID taskId);
}
