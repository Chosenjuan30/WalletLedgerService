package com.digicore.walletledger.mapper;

import com.digicore.walletledger.domain.Transaction;
import com.digicore.walletledger.dto.request.CreateTransactionRequest;
import com.digicore.walletledger.dto.response.TransactionResponse;
import com.digicore.walletledger.enums.TransactionStatus;
import org.springframework.stereotype.Component;

@Component
public class TransactionMapper {

    public Transaction toEntity(CreateTransactionRequest request) {
        return Transaction.builder()
                .idempotencyKey(request.idempotencyKey())
                .type(request.type())
                .walletId(request.walletId())
                .amount(request.amount())
                .currency(request.currency())
                .status(TransactionStatus.PENDING)
                .build();
    }

    public TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getIdempotencyKey(),
                transaction.getType(),
                transaction.getWalletId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getStatus(),
                transaction.getFailureReason(),
                transaction.getCreatedAt(),
                transaction.getCompletedAt()
        );
    }
}
