package com.rewardstream.rewards.repository;

import com.rewardstream.rewards.domain.LedgerEntryType;
import com.rewardstream.rewards.entity.LedgerEntryEntity;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerRepository extends JpaRepository<LedgerEntryEntity, Long> {

    /** Net balance; may be negative (points owed) after a reversal of already-redeemed points. */
    @Query("select coalesce(sum(e.points), 0) from LedgerEntryEntity e where e.customerId = :customerId")
    long balanceOf(@Param("customerId") String customerId);

    @Query("""
            select coalesce(sum(e.points), 0) from LedgerEntryEntity e
            where e.customerId = :customerId and e.entryType = :type
            """)
    long sumByType(@Param("customerId") String customerId, @Param("type") LedgerEntryType type);

    /** Served by index ix_ledger_customer. */
    Page<LedgerEntryEntity> findByCustomerIdOrderByCreatedAtDescIdDesc(String customerId, Pageable pageable);

    Optional<LedgerEntryEntity> findByTransactionIdAndEntryType(String transactionId, LedgerEntryType type);
}
