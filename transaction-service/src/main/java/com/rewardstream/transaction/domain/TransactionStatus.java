package com.rewardstream.transaction.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Transaction lifecycle (SPEC section 7). Accepting a transaction does NOT mean rewards were credited.
 *
 * <pre>
 * ACCEPTED        -> PENDING_REWARDS, FAILED, REFUNDED
 * PENDING_REWARDS -> REWARDS_CREDITED, FAILED, REFUNDED
 * REWARDS_CREDITED-> REFUNDED
 * FAILED          -> PENDING_REWARDS   (retry)
 * REFUNDED        -> (terminal)
 * </pre>
 */
public enum TransactionStatus {
    ACCEPTED, PENDING_REWARDS, REWARDS_CREDITED, FAILED, REFUNDED;

    public Set<TransactionStatus> allowedNext() {
        return switch (this) {
            case ACCEPTED -> EnumSet.of(PENDING_REWARDS, FAILED, REFUNDED);
            case PENDING_REWARDS -> EnumSet.of(REWARDS_CREDITED, FAILED, REFUNDED);
            case REWARDS_CREDITED -> EnumSet.of(REFUNDED);
            case FAILED -> EnumSet.of(PENDING_REWARDS);
            case REFUNDED -> EnumSet.noneOf(TransactionStatus.class);
        };
    }

    public boolean canTransitionTo(TransactionStatus next) {
        return allowedNext().contains(next);
    }
}
