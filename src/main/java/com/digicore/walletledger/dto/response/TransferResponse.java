package com.digicore.walletledger.dto.response;

public record TransferResponse(
        TransactionResponse debitTransaction,
        TransactionResponse creditTransaction
) {
}
