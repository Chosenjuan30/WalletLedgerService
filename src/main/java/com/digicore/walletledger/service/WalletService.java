package com.digicore.walletledger.service;

import com.digicore.walletledger.dto.request.CreateWalletRequest;
import com.digicore.walletledger.dto.response.WalletResponse;

import java.math.BigDecimal;
import java.util.UUID;

public interface WalletService {

    WalletResponse createWallet(CreateWalletRequest request);

    WalletResponse getWallet(UUID walletId);

    BigDecimal computeBalance(UUID walletId);
}
