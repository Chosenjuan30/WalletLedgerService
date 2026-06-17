package com.digicore.walletledger.dto.request;

import com.digicore.walletledger.enums.Currency;
import com.digicore.walletledger.enums.TransactionType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateTransactionRequest(

        @NotBlank(message = "idempotencyKey must not be blank")
        String idempotencyKey,

        @NotNull(message = "type must not be null")
        TransactionType type,

        @NotNull(message = "walletId must not be null")
        UUID walletId,

        @NotNull(message = "amount must not be null")
        @Positive(message = "amount must be positive")
        @Digits(integer = 17, fraction = 2, message = "amount must have at most 2 decimal places")
        BigDecimal amount,

        @NotNull(message = "currency must not be null")
        Currency currency
) {
}
