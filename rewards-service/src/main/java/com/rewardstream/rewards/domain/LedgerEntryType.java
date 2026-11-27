package com.rewardstream.rewards.domain;

/** Ledger entry kinds. Sign rules (also enforced by a DB CHECK): EARN &gt; 0, REFUND_REVERSAL &lt; 0, REDEEM &lt; 0. */
public enum LedgerEntryType {
    EARN, REFUND_REVERSAL, REDEEM;

    public boolean acceptsPoints(long points) {
        return this == EARN ? points > 0 : points < 0;
    }
}
