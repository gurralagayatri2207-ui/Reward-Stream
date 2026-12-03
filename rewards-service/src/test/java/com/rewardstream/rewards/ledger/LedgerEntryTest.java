package com.rewardstream.rewards.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rewardstream.rewards.domain.LedgerEntryType;
import com.rewardstream.rewards.entity.LedgerEntryEntity;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LedgerEntryTest {

    @Test
    void factories_apply_the_sign_rules() {
        assertThat(LedgerEntryEntity.earn("c", "t", 240, 1, "corr").getPoints()).isEqualTo(240);
        assertThat(LedgerEntryEntity.refundReversal("c", "t", 240, "corr").getPoints()).isEqualTo(-240);
        assertThat(LedgerEntryEntity.redeem("c", UUID.randomUUID(), 100, "corr").getPoints()).isEqualTo(-100);
    }

    @Test
    void zero_or_wrong_sign_points_are_rejected() {
        assertThatThrownBy(() -> LedgerEntryEntity.earn("c", "t", 0, 1, "corr"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LedgerEntryEntity.redeem("c", UUID.randomUUID(), -5, "corr"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(LedgerEntryType.REFUND_REVERSAL.acceptsPoints(1)).isFalse();
    }
}
