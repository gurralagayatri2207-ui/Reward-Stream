package com.rewardstream.rewards.repository;

import com.rewardstream.rewards.entity.TransactionProjectionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionProjectionRepository extends JpaRepository<TransactionProjectionEntity, String> {

    /** Served by index ix_projection_customer. */
    Page<TransactionProjectionEntity> findByCustomerIdOrderByOccurredAtDesc(String customerId, Pageable pageable);
}
