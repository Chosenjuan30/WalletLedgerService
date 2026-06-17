package com.digicore.walletledger.exception;

public class DuplicateTransactionException extends RuntimeException {

    public DuplicateTransactionException(String idempotencyKey) {
        super("Transaction with idempotencyKey already exists: " + idempotencyKey);
    }
}
