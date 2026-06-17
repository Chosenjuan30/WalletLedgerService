package com.digicore.walletledger.dto.response;

import com.digicore.walletledger.enums.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record LedgerEntryResponse(
        UUID id,
        UUID transactionId,
        UUID walletId,
        TransactionType type,
        BigDecimal amount,
        BigDecimal runningBalance,
        LocalDateTime createdAt
) {
}
