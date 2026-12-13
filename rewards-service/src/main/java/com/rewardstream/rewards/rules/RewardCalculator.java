package com.rewardstream.rewards.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Pure reward math. Money is BigDecimal only; points = floor(amount x rate). */
public final class RewardCalculator {

    public record Result(long points, RewardRule rule) { }

    private RewardCalculator() { }

    public static long points(BigDecimal amountUsd, BigDecimal pointsPerUsd) {
        if (amountUsd == null || amountUsd.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        if (pointsPerUsd == null || pointsPerUsd.signum() < 0) {
            throw new IllegalArgumentException("rate must be non-negative");
        }
        return amountUsd.multiply(pointsPerUsd).setScale(0, RoundingMode.FLOOR).longValueExact();
    }

    /**
     * Picks the rule effective at the transaction time (latest start wins if windows overlap).
     * Falls back to the OTHER rule when the category has no rule; throws if neither exists.
     */
    public static Result calculate(BigDecimal amountUsd, RewardCategory category,
                                   Instant occurredAt, List<RewardRule> rules) {
        RewardRule rule = select(category, occurredAt, rules)
                .or(() -> select(RewardCategory.OTHER, occurredAt, rules))
                .orElseThrow(() -> new IllegalStateException(
                        "no reward rule effective at " + occurredAt + " for " + category));
        return new Result(points(amountUsd, rule.pointsPerUsd()), rule);
    }

    static Optional<RewardRule> select(RewardCategory category, Instant at, List<RewardRule> rules) {
        RewardRule best = null;
        for (RewardRule r : rules) {
            if (r.appliesAt(category, at)
                    && (best == null || r.effectiveFrom().isAfter(best.effectiveFrom()))) {
                best = r;
            }
        }
        return Optional.ofNullable(best);
    }
}
