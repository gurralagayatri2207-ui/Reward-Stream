package com.rewardstream.rewards.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RewardCalculatorTest {

    private static final Instant T0 = Instant.parse("2000-01-01T00:00:00Z");
    private static final List<RewardRule> RULES = List.of(
            new RewardRule(1, RewardCategory.GROCERY, new BigDecimal("2"), T0, null),
            new RewardRule(2, RewardCategory.OTHER, new BigDecimal("1"), T0, null));

    @Test
    void specExample_125_50_grocery_is_251() {
        assertEquals(251, RewardCalculator.points(new BigDecimal("125.50"), new BigDecimal("2")));
    }

    @Test
    void acceptanceExample_120_grocery_is_240() {
        assertEquals(240, RewardCalculator.points(new BigDecimal("120.00"), new BigDecimal("2")));
    }

    @Test
    void floors_never_rounds_up() {
        assertEquals(0, RewardCalculator.points(new BigDecimal("0.49"), BigDecimal.ONE));
        assertEquals(2, RewardCalculator.points(new BigDecimal("2.99"), BigDecimal.ONE));
    }

    @Test
    void rejects_non_positive_amount() {
        assertThrows(IllegalArgumentException.class,
                () -> RewardCalculator.points(BigDecimal.ZERO, BigDecimal.ONE));
    }

    @Test
    void unknown_category_rule_falls_back_to_other() {
        var r = RewardCalculator.calculate(new BigDecimal("10"), RewardCategory.FUEL, Instant.now(), RULES);
        assertEquals(10, r.points());
        assertEquals(2, r.rule().id());
    }

    @Test
    void effective_dating_keeps_history_reproducible() {
        Instant change = Instant.parse("2026-01-01T00:00:00Z");
        List<RewardRule> rules = List.of(
                new RewardRule(1, RewardCategory.GROCERY, new BigDecimal("2"), T0, change),
                new RewardRule(3, RewardCategory.GROCERY, new BigDecimal("4"), change, null),
                new RewardRule(2, RewardCategory.OTHER, BigDecimal.ONE, T0, null));
        var before = RewardCalculator.calculate(new BigDecimal("100"), RewardCategory.GROCERY,
                Instant.parse("2025-12-31T23:59:59Z"), rules);
        var after = RewardCalculator.calculate(new BigDecimal("100"), RewardCategory.GROCERY, change, rules);
        assertEquals(200, before.points());
        assertEquals(400, after.points());
    }

    @Test
    void category_mapping_covers_sparkov_and_flags_unknown() {
        assertEquals(RewardCategory.GROCERY, CategoryMapper.map("grocery_pos").category());
        assertEquals(RewardCategory.DINING, CategoryMapper.map("food_dining").category());
        assertEquals(RewardCategory.FUEL, CategoryMapper.map("gas_transport").category());
        assertEquals(RewardCategory.TRAVEL, CategoryMapper.map("travel").category());
        assertEquals(RewardCategory.OTHER, CategoryMapper.map("shopping_net").category());
        var unknown = CategoryMapper.map("space_tourism");
        assertEquals(RewardCategory.OTHER, unknown.category());
        assertEquals(false, unknown.known());
    }
}
