package com.rewardstream.transaction.entity;

import com.rewardstream.transaction.domain.IllegalStatusTransitionException;
import com.rewardstream.transaction.domain.TransactionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A submitted purchase. Customer and merchant are referenced by id (the FKs live inside this service schema).
 * Status changes only through {@link #transitionTo}, which enforces the documented lifecycle; the
 * version column gives optimistic locking against concurrent status updates.
 */
@Entity
@Table(name = "transactions")
public class TransactionEntity {

    @Id
    private UUID id;

    @Column(name = "external_transaction_id", nullable = false, length = 100, updatable = false)
    private String externalTransactionId;

    @Column(name = "customer_id", nullable = false, length = 64, updatable = false)
    private String customerId;

    @Column(name = "merchant_id", nullable = false, length = 64, updatable = false)
    private String merchantId;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal amount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(nullable = false, length = 40, updatable = false)
    private String category;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TransactionStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TransactionEntity() { }

    public TransactionEntity(UUID id, String externalTransactionId, String customerId, String merchantId,
                             BigDecimal amount, String category, Instant occurredAt) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        this.id = Objects.requireNonNull(id);
        this.externalTransactionId = Objects.requireNonNull(externalTransactionId);
        this.customerId = Objects.requireNonNull(customerId);
        this.merchantId = Objects.requireNonNull(merchantId);
        this.amount = amount.setScale(2, RoundingMode.UNNECESSARY); // throws if more than 2 decimals
        this.currency = "USD";
        this.category = Objects.requireNonNull(category);
        this.occurredAt = Objects.requireNonNull(occurredAt);
        this.status = TransactionStatus.ACCEPTED;
    }

    public void transitionTo(TransactionStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStatusTransitionException(status, next);
        }
        status = next;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getExternalTransactionId() { return externalTransactionId; }
    public String getCustomerId() { return customerId; }
    public String getMerchantId() { return merchantId; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getCategory() { return category; }
    public Instant getOccurredAt() { return occurredAt; }
    public TransactionStatus getStatus() { return status; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
