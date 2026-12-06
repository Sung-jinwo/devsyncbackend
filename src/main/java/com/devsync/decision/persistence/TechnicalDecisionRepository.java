package com.devsync.decision.persistence;
import java.util.List; import java.util.Optional; import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.devsync.decision.domain.TechnicalDecisionEntity;
public interface TechnicalDecisionRepository extends JpaRepository<TechnicalDecisionEntity,UUID>{List<TechnicalDecisionEntity> findAllByProjectIdOrderByCreatedAtDesc(UUID projectId);Optional<TechnicalDecisionEntity> findByIdAndProjectId(UUID id,UUID projectId);}
