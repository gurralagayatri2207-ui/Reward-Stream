package com.rewardstream.transaction.domain;

import static com.rewardstream.transaction.domain.TransactionStatus.ACCEPTED;
import static com.rewardstream.transaction.domain.TransactionStatus.FAILED;
import static com.rewardstream.transaction.domain.TransactionStatus.PENDING_REWARDS;
import static com.rewardstream.transaction.domain.TransactionStatus.REFUNDED;
import static com.rewardstream.transaction.domain.TransactionStatus.REWARDS_CREDITED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rewardstream.transaction.entity.TransactionEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionStatusTest {

    private static TransactionEntity newTxn(String amount) {
        return new TransactionEntity(UUID.randomUUID(), "ext-1", "cus_1", "mer_1",
                new BigDecimal(amount), "GROCERY", Instant.parse("2026-01-05T10:00:00Z"));
    }

    @Test
    void happy_path_then_refund() {
        var t = newTxn("120.00");
        assertThat(t.getStatus()).isEqualTo(ACCEPTED);
        t.transitionTo(PENDING_REWARDS);
        t.transitionTo(REWARDS_CREDITED);
        t.transitionTo(REFUNDED);
        assertThat(t.getStatus()).isEqualTo(REFUNDED);
    }

    @Test
    void failed_can_be_retried() {
        assertThat(FAILED.canTransitionTo(PENDING_REWARDS)).isTrue();
        assertThat(FAILED.canTransitionTo(REWARDS_CREDITED)).isFalse();
    }

    @Test
    void refunded_is_terminal_and_credit_needs_pending_first() {
        assertThat(REFUNDED.allowedNext()).isEmpty();
        assertThat(ACCEPTED.canTransitionTo(REWARDS_CREDITED)).isFalse();
        var t = newTxn("10.00");
        assertThatThrownBy(() -> t.transitionTo(REWARDS_CREDITED))
                .isInstanceOf(IllegalStatusTransitionException.class)
                .hasMessageContaining("ACCEPTED -> REWARDS_CREDITED");
    }

    @Test
    void entity_rejects_bad_amounts_and_forces_usd() {
        assertThatThrownBy(() -> newTxn("0")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> newTxn("-1.00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> newTxn("1.005")).isInstanceOf(ArithmeticException.class);
        var t = newTxn("125.5");
        assertThat(t.getAmount()).isEqualByComparingTo("125.50");
        assertThat(t.getAmount().scale()).isEqualTo(2);
        assertThat(t.getCurrency()).isEqualTo("USD");
    }
}
