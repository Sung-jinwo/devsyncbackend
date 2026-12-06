package com.devsync.task.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.devsync.task.domain.TaskActivityEntity;

public interface TaskActivityRepository extends JpaRepository<TaskActivityEntity, UUID> {
    List<TaskActivityEntity> findAllByTaskIdOrderByCreatedAtAsc(UUID taskId);
}
