package com.rewardstream.contracts;

/** Versioned event type names (SPEC section 8). The suffix is the schema version. */
public final class EventTypes {

    public static final String TRANSACTION_CREATED_V1 = "transaction.created.v1";
    public static final String TRANSACTION_REFUNDED_V1 = "transaction.refunded.v1";
    public static final String REWARDS_CREDITED_V1 = "rewards.credited.v1";
    public static final String REWARDS_REVERSED_V1 = "rewards.reversed.v1";

    private EventTypes() { }
}
