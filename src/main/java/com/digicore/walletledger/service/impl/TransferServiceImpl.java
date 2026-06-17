package com.digicore.walletledger.service.impl;

import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.request.CreateTransactionRequest;
import com.digicore.walletledger.dto.request.TransferRequest;
import com.digicore.walletledger.dto.response.TransactionResponse;
import com.digicore.walletledger.dto.response.TransferResponse;
import com.digicore.walletledger.enums.TransactionType;
import com.digicore.walletledger.exception.InsufficientFundsException;
import com.digicore.walletledger.exception.WalletNotFoundException;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.TransactionService;
import com.digicore.walletledger.service.TransferService;
import com.digicore.walletledger.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Service
public class TransferServiceImpl implements TransferService {

    private final TransactionService transactionService;
    private final WalletService walletService;
    private final WalletRepository walletRepository;

    public TransferServiceImpl(TransactionService transactionService,
                                WalletService walletService,
                                WalletRepository walletRepository) {
        this.transactionService = transactionService;
        this.walletService = walletService;
        this.walletRepository = walletRepository;
    }

    /**
     * Atomic inter-wallet transfer.
     * Debits the source and credits the destination in a single transaction.
     * If either side fails, both roll back.
     */
    @Override
    @Transactional
    public TransferResponse transfer(TransferRequest request) {
        log.info("Transfer request: from={} to={} amount={}",
                request.sourceWalletId(), request.destinationWalletId(), request.amount());

        // Validate both wallets exist
        Wallet sourceWallet = walletRepository.findById(request.sourceWalletId())
                .orElseThrow(() -> new WalletNotFoundException(request.sourceWalletId()));
        Wallet destinationWallet = walletRepository.findById(request.destinationWalletId())
                .orElseThrow(() -> new WalletNotFoundException(request.destinationWalletId()));

        // Validate source has sufficient balance
        BigDecimal sourceBalance = walletService.computeBalance(sourceWallet.getId());
        if (sourceBalance.compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException(
                    String.format("Source wallet insufficient funds: available=%s, requested=%s",
                            sourceBalance, request.amount()));
        }

        // Debit the source wallet
        CreateTransactionRequest debitRequest = new CreateTransactionRequest(
                request.idempotencyKey() + "-debit",
                TransactionType.DEBIT,
                request.sourceWalletId(),
                request.amount(),
                sourceWallet.getCurrency()
        );

        // Credit the destination wallet
        CreateTransactionRequest creditRequest = new CreateTransactionRequest(
                request.idempotencyKey() + "-credit",
                TransactionType.CREDIT,
                request.destinationWalletId(),
                request.amount(),
                destinationWallet.getCurrency()
        );

        TransactionResponse debit = transactionService.submitTransaction(debitRequest);
        log.info("Debit transaction id={} status={}", debit.id(), debit.status());

        TransactionResponse credit = transactionService.submitTransaction(creditRequest);
        log.info("Credit transaction id={} status={}", credit.id(), credit.status());

        return new TransferResponse(debit, credit);
    }
}
