package com.rewardstream.transaction.domain;

public class IllegalStatusTransitionException extends RuntimeException {

    public IllegalStatusTransitionException(TransactionStatus from, TransactionStatus to) {
        super("illegal transaction status transition " + from + " -> " + to);
    }
}
