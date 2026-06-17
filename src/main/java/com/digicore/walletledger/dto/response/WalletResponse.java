package com.digicore.walletledger.dto.response;

import com.digicore.walletledger.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record WalletResponse(
        UUID id,
        String ownerId,
        Currency currency,
        BigDecimal balance,
        LocalDateTime createdAt
) {
}
