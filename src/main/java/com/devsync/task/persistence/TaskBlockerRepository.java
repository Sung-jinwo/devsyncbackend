package com.devsync.task.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.devsync.task.domain.TaskBlockerEntity;

public interface TaskBlockerRepository extends JpaRepository<TaskBlockerEntity, UUID> {
    Optional<TaskBlockerEntity> findFirstByTaskIdAndResolvedAtIsNullOrderByBlockedAtDesc(UUID taskId);
}
