package com.rewardstream.contracts;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Payload of {@value EventTypes#TRANSACTION_CREATED_V1}. Produced by the transaction service (via its outbox),
 * consumed by the rewards service. Amount is a BigDecimal with 2 decimals, USD only.
 */
public record TransactionCreatedV1(
        UUID eventId,
        String eventType,
        int schemaVersion,
        UUID transactionId,
        String customerId,
        Instant occurredAt,
        String correlationId,
        String externalTransactionId,
        String merchantId,
        BigDecimal amount,
        String currency,
        String category) {

    public static final int SCHEMA_VERSION = 1;

    public TransactionCreatedV1 {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(transactionId, "transactionId");
        Objects.requireNonNull(occurredAt, "occurredAt");
        requireText(customerId, "customerId");
        requireText(correlationId, "correlationId");
        requireText(externalTransactionId, "externalTransactionId");
        requireText(merchantId, "merchantId");
        requireText(category, "category");
        if (!EventTypes.TRANSACTION_CREATED_V1.equals(eventType)) {
            throw new IllegalArgumentException("eventType must be " + EventTypes.TRANSACTION_CREATED_V1);
        }
        if (schemaVersion != SCHEMA_VERSION) {
            throw new IllegalArgumentException("schemaVersion must be " + SCHEMA_VERSION);
        }
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2) {
            throw new IllegalArgumentException("amount must be positive with at most 2 decimals");
        }
        if (!"USD".equals(currency)) {
            throw new IllegalArgumentException("currency must be USD");
        }
    }

    /** Convenience factory that fills eventType and schemaVersion. */
    public static TransactionCreatedV1 of(UUID eventId, UUID transactionId, String customerId, Instant occurredAt,
                                          String correlationId, String externalTransactionId, String merchantId,
                                          BigDecimal amount, String category) {
        return new TransactionCreatedV1(eventId, EventTypes.TRANSACTION_CREATED_V1, SCHEMA_VERSION, transactionId,
                customerId, occurredAt, correlationId, externalTransactionId, merchantId, amount, "USD", category);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
    }
}
