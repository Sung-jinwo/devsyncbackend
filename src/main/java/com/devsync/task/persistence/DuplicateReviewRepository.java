package com.devsync.task.persistence;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.devsync.task.domain.DuplicateReviewEntity;

public interface DuplicateReviewRepository extends JpaRepository<DuplicateReviewEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<DuplicateReviewEntity> findByConfirmationToken(String confirmationToken);
}
