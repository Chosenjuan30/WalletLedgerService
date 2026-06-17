package com.digicore.walletledger.dto.response;

import com.digicore.walletledger.enums.Currency;
import com.digicore.walletledger.enums.TransactionStatus;
import com.digicore.walletledger.enums.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        String idempotencyKey,
        TransactionType type,
        UUID walletId,
        BigDecimal amount,
        Currency currency,
        TransactionStatus status,
        String failureReason,
        LocalDateTime createdAt,
        LocalDateTime completedAt
) {
}
