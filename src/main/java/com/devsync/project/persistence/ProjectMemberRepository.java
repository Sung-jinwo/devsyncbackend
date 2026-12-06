package com.devsync.project.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.devsync.project.domain.MembershipRole;
import com.devsync.project.domain.ProjectMemberEntity;

public interface ProjectMemberRepository extends JpaRepository<ProjectMemberEntity, UUID> {

    Optional<ProjectMemberEntity> findByProjectIdAndUserId(UUID projectId, UUID userId);

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    List<ProjectMemberEntity> findAllByProjectIdOrderByJoinedAt(UUID projectId);

    List<ProjectMemberEntity> findAllByUserId(UUID userId);

    long countByProjectIdAndMembershipRole(UUID projectId, MembershipRole membershipRole);
}
