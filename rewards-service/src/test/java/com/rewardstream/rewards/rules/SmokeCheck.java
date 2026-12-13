package com.rewardstream.rewards.rules;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Dependency-free check so the pure domain can be verified with plain javac (no Maven needed). */
public final class SmokeCheck {
    private static int failures;

    private static void eq(String name, Object expected, Object actual) {
        boolean ok = expected.equals(actual);
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : " expected=" + expected + " actual=" + actual));
        if (!ok) failures++;
    }

    public static void main(String[] args) {
        Instant t0 = Instant.parse("2000-01-01T00:00:00Z");
        Instant change = Instant.parse("2026-01-01T00:00:00Z");
        eq("125.50 grocery x2 = 251", 251L, RewardCalculator.points(new BigDecimal("125.50"), new BigDecimal("2")));
        eq("120.00 grocery x2 = 240", 240L, RewardCalculator.points(new BigDecimal("120.00"), new BigDecimal("2")));
        eq("0.49 x1 floors to 0", 0L, RewardCalculator.points(new BigDecimal("0.49"), BigDecimal.ONE));
        eq("2.99 x1 floors to 2", 2L, RewardCalculator.points(new BigDecimal("2.99"), BigDecimal.ONE));
        List<RewardRule> rules = List.of(
                new RewardRule(1, RewardCategory.GROCERY, new BigDecimal("2"), t0, change),
                new RewardRule(3, RewardCategory.GROCERY, new BigDecimal("4"), change, null),
                new RewardRule(2, RewardCategory.OTHER, BigDecimal.ONE, t0, null));
        eq("rule before change = 200", 200L, RewardCalculator.calculate(new BigDecimal("100"),
                RewardCategory.GROCERY, Instant.parse("2025-12-31T23:59:59Z"), rules).points());
        eq("rule at change = 400", 400L, RewardCalculator.calculate(new BigDecimal("100"),
                RewardCategory.GROCERY, change, rules).points());
        eq("fuel falls back to OTHER = 10", 10L, RewardCalculator.calculate(new BigDecimal("10"),
                RewardCategory.FUEL, Instant.now(), rules).points());
        eq("grocery_net -> GROCERY", RewardCategory.GROCERY, CategoryMapper.map("grocery_net").category());
        eq("gas_transport -> FUEL", RewardCategory.FUEL, CategoryMapper.map("gas_transport").category());
        eq("unknown -> OTHER", RewardCategory.OTHER, CategoryMapper.map("space_tourism").category());
        eq("unknown flagged", Boolean.FALSE, CategoryMapper.map("space_tourism").known());
        boolean threw = false;
        try { RewardCalculator.points(BigDecimal.ZERO, BigDecimal.ONE); } catch (IllegalArgumentException e) { threw = true; }
        eq("zero amount rejected", Boolean.TRUE, threw);
        if (failures > 0) { System.out.println(failures + " FAILED"); System.exit(1); }
        System.out.println("ALL PASSED");
    }
}
