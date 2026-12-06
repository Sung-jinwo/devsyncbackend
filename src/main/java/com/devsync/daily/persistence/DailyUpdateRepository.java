package com.devsync.daily.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.devsync.daily.domain.DailyUpdateEntity;

public interface DailyUpdateRepository extends JpaRepository<DailyUpdateEntity, UUID> {
    boolean existsByProjectIdAndUserIdAndUpdateDate(UUID projectId, UUID userId, LocalDate date);
    List<DailyUpdateEntity> findAllByProjectIdOrderByUpdateDateDescCreatedAtAsc(UUID projectId);
    List<DailyUpdateEntity> findAllByProjectIdAndUpdateDateOrderByCreatedAtAsc(UUID projectId, LocalDate date);
}
