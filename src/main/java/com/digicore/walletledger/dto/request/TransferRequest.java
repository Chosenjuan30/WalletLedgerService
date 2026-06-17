package com.digicore.walletledger.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.UUID;

public record TransferRequest(

        @NotBlank(message = "idempotencyKey must not be blank")
        String idempotencyKey,

        @NotNull(message = "sourceWalletId must not be null")
        UUID sourceWalletId,

        @NotNull(message = "destinationWalletId must not be null")
        UUID destinationWalletId,

        @NotNull(message = "amount must not be null")
        @Positive(message = "amount must be positive")
        @Digits(integer = 17, fraction = 2, message = "amount must have at most 2 decimal places")
        BigDecimal amount
) {
}
