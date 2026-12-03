package com.rewardstream.rewards.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * The rewards service's own read copy of a transaction, built from events. It is not a foreign key to the
 * transaction service's database (each service owns its schema).
 */
@Entity
@Table(name = "transaction_projections")
public class TransactionProjectionEntity {

    @Id
    @Column(name = "transaction_id", length = 64)
    private String transactionId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 40)
    private String category;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TransactionProjectionEntity() { }

    public TransactionProjectionEntity(String transactionId, String customerId, BigDecimal amount, String category,
                                       Instant occurredAt, String status) {
        this.transactionId = transactionId;
        this.customerId = customerId;
        this.amount = amount;
        this.category = category;
        this.occurredAt = occurredAt;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public void setStatus(String status) { this.status = status; }

    public String getTransactionId() { return transactionId; }
    public String getCustomerId() { return customerId; }
    public BigDecimal getAmount() { return amount; }
    public String getCategory() { return category; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
