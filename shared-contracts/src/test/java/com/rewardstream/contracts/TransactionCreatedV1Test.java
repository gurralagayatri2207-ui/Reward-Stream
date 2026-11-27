package com.rewardstream.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionCreatedV1Test {

    private static final ObjectMapper JSON = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private static TransactionCreatedV1 sample(BigDecimal amount) {
        return TransactionCreatedV1.of(UUID.randomUUID(), UUID.randomUUID(), "cus_abc",
                Instant.parse("2026-01-05T10:00:00Z"), "corr-1", "ext-1", "mer_1", amount, "GROCERY");
    }

    @Test
    void factory_sets_type_version_and_currency() {
        var e = sample(new BigDecimal("120.00"));
        assertThat(e.eventType()).isEqualTo("transaction.created.v1");
        assertThat(e.schemaVersion()).isEqualTo(1);
        assertThat(e.currency()).isEqualTo("USD");
    }

    @Test
    void json_round_trip_keeps_exact_amount_and_fields() throws Exception {
        var e = sample(new BigDecimal("125.50"));
        String json = JSON.writeValueAsString(e);
        assertThat(json).contains("\"eventType\":\"transaction.created.v1\"", "\"amount\":125.50",
                "\"occurredAt\":\"2026-01-05T10:00:00Z\"");
        assertThat(JSON.readValue(json, TransactionCreatedV1.class)).isEqualTo(e);
    }

    @Test
    void rejects_invalid_payloads() {
        assertThatThrownBy(() -> sample(BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sample(new BigDecimal("1.234"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TransactionCreatedV1(UUID.randomUUID(), "transaction.created.v2", 1,
                UUID.randomUUID(), "c", Instant.now(), "x", "e", "m", BigDecimal.TEN, "USD", "OTHER"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TransactionCreatedV1(UUID.randomUUID(), EventTypes.TRANSACTION_CREATED_V1, 1,
                UUID.randomUUID(), "c", Instant.now(), "x", "e", "m", BigDecimal.TEN, "EUR", "OTHER"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
