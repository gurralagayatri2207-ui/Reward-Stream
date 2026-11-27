package com.rewardstream.transaction.repository;

import com.rewardstream.transaction.entity.TransactionIdempotencyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionIdempotencyRepository extends JpaRepository<TransactionIdempotencyEntity, String> { }
