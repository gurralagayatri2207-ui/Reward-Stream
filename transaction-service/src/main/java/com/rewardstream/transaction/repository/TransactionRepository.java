package com.rewardstream.transaction.repository;

import com.rewardstream.transaction.domain.TransactionStatus;
import com.rewardstream.transaction.entity.TransactionEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<TransactionEntity, UUID> {

    Optional<TransactionEntity> findByExternalTransactionId(String externalTransactionId);

    /** Served by index ix_transactions_customer_time. */
    Page<TransactionEntity> findByCustomerIdOrderByOccurredAtDesc(String customerId, Pageable pageable);

    long countByStatus(TransactionStatus status);
}
