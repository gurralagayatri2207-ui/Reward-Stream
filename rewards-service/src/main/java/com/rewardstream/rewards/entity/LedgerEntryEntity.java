package com.rewardstream.rewards.entity;

import com.rewardstream.rewards.domain.LedgerEntryType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * One append-only ledger row. Hibernate never issues UPDATEs for it (@Immutable) and a database trigger
 * rejects UPDATE/DELETE as a second line of defence. Balance = SUM(points) for a customer.
 */
@Entity
@Immutable
@Table(name = "reward_ledger")
public class LedgerEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20)
    private LedgerEntryType entryType;

    @Column(nullable = false)
    private long points;

    @Column(name = "transaction_id", length = 64)
    private String transactionId;

    @Column(name = "redemption_id")
    private UUID redemptionId;

    @Column(name = "rule_id")
    private Long ruleId;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntryEntity() { }

    private LedgerEntryEntity(String customerId, LedgerEntryType type, long points, String transactionId,
                              UUID redemptionId, Long ruleId, String correlationId) {
        if (!type.acceptsPoints(points)) {
            throw new IllegalArgumentException(type + " cannot carry " + points + " points");
        }
        this.customerId = Objects.requireNonNull(customerId);
        this.entryType = type;
        this.points = points;
        this.transactionId = transactionId;
        this.redemptionId = redemptionId;
        this.ruleId = ruleId;
        this.correlationId = correlationId;
    }

    public static LedgerEntryEntity earn(String customerId, String transactionId, long points, long ruleId,
                                         String correlationId) {
        return new LedgerEntryEntity(customerId, LedgerEntryType.EARN, points,
                Objects.requireNonNull(transactionId), null, ruleId, correlationId);
    }

    public static LedgerEntryEntity refundReversal(String customerId, String transactionId, long earnedPoints,
                                                   String correlationId) {
        return new LedgerEntryEntity(customerId, LedgerEntryType.REFUND_REVERSAL, -earnedPoints,
                Objects.requireNonNull(transactionId), null, null, correlationId);
    }

    public static LedgerEntryEntity redeem(String customerId, UUID redemptionId, long points, String correlationId) {
        return new LedgerEntryEntity(customerId, LedgerEntryType.REDEEM, -points,
                null, Objects.requireNonNull(redemptionId), null, correlationId);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getCustomerId() { return customerId; }
    public LedgerEntryType getEntryType() { return entryType; }
    public long getPoints() { return points; }
    public String getTransactionId() { return transactionId; }
    public UUID getRedemptionId() { return redemptionId; }
    public Long getRuleId() { return ruleId; }
    public String getCorrelationId() { return correlationId; }
    public Instant getCreatedAt() { return createdAt; }
}
