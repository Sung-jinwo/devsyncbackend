package com.devsync.project.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.devsync.project.domain.ProjectEntity;

public interface ProjectRepository extends JpaRepository<ProjectEntity, UUID> {

    List<ProjectEntity> findAllByIdInOrderByCreatedAtDesc(Collection<UUID> ids);

    List<ProjectEntity> findAllByOrderByCreatedAtDesc();
}
