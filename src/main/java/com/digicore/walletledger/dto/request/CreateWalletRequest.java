package com.digicore.walletledger.dto.request;

import com.digicore.walletledger.enums.Currency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateWalletRequest(

        @NotBlank(message = "ownerId must not be blank")
        String ownerId,

        @NotNull(message = "currency must not be null")
        Currency currency
) {
}
