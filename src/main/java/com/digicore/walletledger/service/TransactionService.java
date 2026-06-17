package com.digicore.walletledger.service;

import com.digicore.walletledger.dto.request.CreateTransactionRequest;
import com.digicore.walletledger.dto.response.TransactionResponse;

import java.util.UUID;

public interface TransactionService {

    TransactionResponse submitTransaction(CreateTransactionRequest request);

    TransactionResponse getTransaction(UUID transactionId);
}
