package com.rewardstream.rewards.rules;

import java.math.BigDecimal;
import java.time.Instant;

/** One effective-dated rate. effectiveTo is exclusive; null means open ended. */
public record RewardRule(long id, RewardCategory category, BigDecimal pointsPerUsd,
                         Instant effectiveFrom, Instant effectiveTo) {

    public boolean appliesAt(RewardCategory cat, Instant at) {
        return category == cat
                && !at.isBefore(effectiveFrom)
                && (effectiveTo == null || at.isBefore(effectiveTo));
    }
}
