package com.rewardstream.rewards.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rewardstream.rewards.PostgresTestcontainersConfig;
import com.rewardstream.rewards.domain.LedgerEntryType;
import com.rewardstream.rewards.entity.LedgerEntryEntity;
import com.rewardstream.rewards.entity.RewardRuleEntity;
import com.rewardstream.rewards.entity.TransactionProjectionEntity;
import com.rewardstream.rewards.rules.CategoryMapper;
import com.rewardstream.rewards.rules.RewardCalculator;
import com.rewardstream.rewards.rules.RewardCategory;
import com.rewardstream.rewards.rules.RewardRule;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

/** Real Flyway migrations on PostgreSQL in Docker, then repository queries, constraints and the ledger trigger. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestcontainersConfig.class)
class RewardsPersistenceIT {

    private static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");

    @Autowired RewardRuleRepository rules;
    @Autowired LedgerRepository ledger;
    @Autowired TransactionProjectionRepository projections;
    @Autowired EntityManager em;

    private List<RewardRule> effectiveRules(Instant at) {
        return rules.findEffectiveAt(at).stream().map(RewardRuleEntity::toRule).toList();
    }

    @Test
    void seeded_rules_match_spec_table() {
        Map<RewardCategory, BigDecimal> rates = rules.findEffectiveAt(NOW).stream()
                .collect(Collectors.toMap(RewardRuleEntity::getCategory, RewardRuleEntity::getPointsPerUsd));
        assertThat(rates).hasSize(5);
        assertThat(rates.get(RewardCategory.GROCERY)).isEqualByComparingTo("2");
        assertThat(rates.get(RewardCategory.DINING)).isEqualByComparingTo("3");
        assertThat(rates.get(RewardCategory.TRAVEL)).isEqualByComparingTo("3");
        assertThat(rates.get(RewardCategory.FUEL)).isEqualByComparingTo("2");
        assertThat(rates.get(RewardCategory.OTHER)).isEqualByComparingTo("1");
    }

    @Test
    void rules_loaded_from_database_give_spec_examples() {
        var grocery = CategoryMapper.map("grocery_pos").category();
        assertThat(RewardCalculator.calculate(new BigDecimal("125.50"), grocery, NOW, effectiveRules(NOW)).points())
                .isEqualTo(251);
        assertThat(RewardCalculator.calculate(new BigDecimal("120.00"), grocery, NOW, effectiveRules(NOW)).points())
                .isEqualTo(240);
        var unknown = CategoryMapper.map("space_tourism").category();
        assertThat(RewardCalculator.calculate(new BigDecimal("10.99"), unknown, NOW, effectiveRules(NOW)).points())
                .isEqualTo(10);
    }

    @Test
    void rate_change_is_effective_dated_and_history_stays_reproducible() {
        Instant change = Instant.parse("2026-03-01T00:00:00Z");
        var old = rules.findByCategoryOrderByEffectiveFromAsc(RewardCategory.DINING).get(0);
        old.endAt(change);
        rules.save(new RewardRuleEntity(RewardCategory.DINING, new BigDecimal("5"), change));
        rules.flush();
        em.clear();

        var before = RewardCalculator.calculate(new BigDecimal("100.00"), RewardCategory.DINING,
                Instant.parse("2026-02-28T23:59:59Z"), effectiveRules(Instant.parse("2026-02-28T23:59:59Z")));
        var after = RewardCalculator.calculate(new BigDecimal("100.00"), RewardCategory.DINING, NOW,
                effectiveRules(NOW));
        assertThat(before.points()).isEqualTo(300);
        assertThat(after.points()).isEqualTo(500);
        assertThat(before.rule().id()).isNotEqualTo(after.rule().id());
    }

    @Test
    void balance_is_sum_of_append_only_entries_and_can_go_negative() {
        long ruleId = rules.findEffectiveAt(NOW).get(0).getId();
        ledger.save(LedgerEntryEntity.earn("cus_1", "t1", 240, ruleId, "c1"));
        ledger.save(LedgerEntryEntity.earn("cus_1", "t2", 60, ruleId, "c2"));
        ledger.save(LedgerEntryEntity.redeem("cus_1", UUID.randomUUID(), 250, "c3"));
        ledger.save(LedgerEntryEntity.refundReversal("cus_1", "t1", 240, "c4"));
        ledger.save(LedgerEntryEntity.earn("cus_2", "t9", 999, ruleId, "c5"));
        ledger.flush();

        assertThat(ledger.balanceOf("cus_1")).isEqualTo(-190);   // points owed, exposed as negative
        assertThat(ledger.sumByType("cus_1", LedgerEntryType.EARN)).isEqualTo(300);
        assertThat(ledger.sumByType("cus_1", LedgerEntryType.REDEEM)).isEqualTo(-250);
        assertThat(ledger.balanceOf("nobody")).isZero();
        assertThat(ledger.findByCustomerIdOrderByCreatedAtDescIdDesc("cus_1", PageRequest.of(0, 10)))
                .hasSize(4);
        assertThat(ledger.findByTransactionIdAndEntryType("t1", LedgerEntryType.EARN)).isPresent();
    }

    @Test
    void duplicate_earn_for_same_transaction_is_rejected_by_database() {
        long ruleId = rules.findEffectiveAt(NOW).get(0).getId();
        ledger.saveAndFlush(LedgerEntryEntity.earn("cus_1", "t-dup", 240, ruleId, "c1"));
        assertThatThrownBy(() -> ledger.saveAndFlush(LedgerEntryEntity.earn("cus_1", "t-dup", 240, ruleId, "c2")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining("uq_ledger_txn_type");
    }

    @Test
    void database_rejects_wrong_sign_even_if_java_checks_are_bypassed() {
        assertThatThrownBy(() -> em.createNativeQuery(
                "insert into reward_ledger (customer_id, entry_type, points, transaction_id) "
                        + "values ('cus_1', 'EARN', -5, 'tx')").executeUpdate())
                .hasStackTraceContaining("ck_ledger_sign");
    }

    @Test
    void ledger_update_is_blocked_by_trigger() {
        long ruleId = rules.findEffectiveAt(NOW).get(0).getId();
        var e = ledger.saveAndFlush(LedgerEntryEntity.earn("cus_1", "t-u", 10, ruleId, "c"));
        assertThatThrownBy(() -> em.createNativeQuery("update reward_ledger set points = 9999 where id = :id")
                .setParameter("id", e.getId()).executeUpdate())
                .hasStackTraceContaining("reward_ledger is append-only");
    }

    @Test
    void ledger_delete_is_blocked_by_trigger() {
        long ruleId = rules.findEffectiveAt(NOW).get(0).getId();
        var e = ledger.saveAndFlush(LedgerEntryEntity.earn("cus_1", "t-d", 10, ruleId, "c"));
        assertThatThrownBy(() -> em.createNativeQuery("delete from reward_ledger where id = :id")
                .setParameter("id", e.getId()).executeUpdate())
                .hasStackTraceContaining("reward_ledger is append-only");
    }

    @Test
    void projection_round_trip_keeps_exact_amount() {
        projections.saveAndFlush(new TransactionProjectionEntity("tx-1", "cus_1", new BigDecimal("125.50"),
                "GROCERY", NOW, "ACCEPTED"));
        em.clear();
        var p = projections.findByCustomerIdOrderByOccurredAtDesc("cus_1", PageRequest.of(0, 5)).getContent();
        assertThat(p).hasSize(1);
        assertThat(p.get(0).getAmount()).isEqualTo(new BigDecimal("125.50"));
    }
}
