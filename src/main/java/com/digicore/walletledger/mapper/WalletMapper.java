package com.digicore.walletledger.mapper;

import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.request.CreateWalletRequest;
import com.digicore.walletledger.dto.response.WalletResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class WalletMapper {

    public Wallet toEntity(CreateWalletRequest request) {
        return Wallet.builder()
                .ownerId(request.ownerId())
                .currency(request.currency())
                .build();
    }

    public WalletResponse toResponse(Wallet wallet, BigDecimal balance) {
        return new WalletResponse(
                wallet.getId(),
                wallet.getOwnerId(),
                wallet.getCurrency(),
                balance,
                wallet.getCreatedAt()
        );
    }
}
