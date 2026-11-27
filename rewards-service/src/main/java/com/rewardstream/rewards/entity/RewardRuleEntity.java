package com.rewardstream.rewards.entity;

import com.rewardstream.rewards.rules.RewardCategory;
import com.rewardstream.rewards.rules.RewardRule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Effective-dated reward rate. Rates are never edited in place: a change end-dates the old row and inserts a
 * new one, so past ledger entries (which reference rule_id) stay reproducible.
 */
@Entity
@Table(name = "reward_rules")
public class RewardRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private RewardCategory category;

    @Column(name = "points_per_usd", nullable = false, precision = 6, scale = 2, updatable = false)
    private BigDecimal pointsPerUsd;

    @Column(name = "effective_from", nullable = false, updatable = false)
    private Instant effectiveFrom;

    @Column(name = "effective_to")
    private Instant effectiveTo;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RewardRuleEntity() { }

    public RewardRuleEntity(RewardCategory category, BigDecimal pointsPerUsd, Instant effectiveFrom) {
        this.category = category;
        this.pointsPerUsd = pointsPerUsd;
        this.effectiveFrom = effectiveFrom;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    /** Closes this rule's window (exclusive end). Only allowed once. */
    public void endAt(Instant end) {
        if (effectiveTo != null) {
            throw new IllegalStateException("rule " + id + " is already end-dated");
        }
        if (!end.isAfter(effectiveFrom)) {
            throw new IllegalArgumentException("end must be after effectiveFrom");
        }
        effectiveTo = end;
    }

    public RewardRule toRule() {
        return new RewardRule(id, category, pointsPerUsd, effectiveFrom, effectiveTo);
    }

    public Long getId() { return id; }
    public RewardCategory getCategory() { return category; }
    public BigDecimal getPointsPerUsd() { return pointsPerUsd; }
    public Instant getEffectiveFrom() { return effectiveFrom; }
    public Instant getEffectiveTo() { return effectiveTo; }
    public Instant getCreatedAt() { return createdAt; }
}
