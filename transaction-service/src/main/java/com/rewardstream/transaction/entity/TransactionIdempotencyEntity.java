package com.rewardstream.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Maps a client idempotency key to the transaction it created. The primary key on idempotency_key makes the
 * database, not application code, the arbiter when two identical requests race.
 */
@Entity
@Table(name = "transaction_idempotency")
public class TransactionIdempotencyEntity {

    @Id
    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    /** SHA-256 hex of the canonical request; a reused key with a different fingerprint is a 409 conflict. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "payload_fingerprint", nullable = false, length = 64, updatable = false)
    private String payloadFingerprint;

    @Column(name = "transaction_id", nullable = false, updatable = false)
    private UUID transactionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TransactionIdempotencyEntity() { }

    public TransactionIdempotencyEntity(String idempotencyKey, String payloadFingerprint, UUID transactionId) {
        this.idempotencyKey = idempotencyKey;
        this.payloadFingerprint = payloadFingerprint;
        this.transactionId = transactionId;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public boolean matches(String fingerprint) {
        return payloadFingerprint.equals(fingerprint);
    }

    public String getIdempotencyKey() { return idempotencyKey; }
    public String getPayloadFingerprint() { return payloadFingerprint; }
    public UUID getTransactionId() { return transactionId; }
    public Instant getCreatedAt() { return createdAt; }
}
