package com.digicore.walletledger.service.impl;

import com.digicore.walletledger.domain.LedgerEntry;
import com.digicore.walletledger.domain.Transaction;
import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.request.CreateTransactionRequest;
import com.digicore.walletledger.dto.response.TransactionResponse;
import com.digicore.walletledger.enums.TransactionStatus;
import com.digicore.walletledger.enums.TransactionType;
import com.digicore.walletledger.exception.TransactionNotFoundException;
import com.digicore.walletledger.exception.WalletNotFoundException;
import com.digicore.walletledger.mapper.TransactionMapper;
import com.digicore.walletledger.repository.LedgerEntryRepository;
import com.digicore.walletledger.repository.TransactionRepository;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.TransactionService;
import com.digicore.walletledger.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransactionMapper transactionMapper;
    private final WalletService walletService;

    public TransactionServiceImpl(TransactionRepository transactionRepository,
                                   WalletRepository walletRepository,
                                   LedgerEntryRepository ledgerEntryRepository,
                                   TransactionMapper transactionMapper,
                                   WalletService walletService) {
        this.transactionRepository = transactionRepository;
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.transactionMapper = transactionMapper;
        this.walletService = walletService;
    }

    @Override
    @Transactional
    public TransactionResponse submitTransaction(CreateTransactionRequest request) {
        log.info("Submitting transaction idempotencyKey={}, type={}, walletId={}, amount={}",
                request.idempotencyKey(), request.type(), request.walletId(), request.amount());

        // Idempotency check — return original if already exists
        var existing = transactionRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existing.isPresent()) {
            log.info("Idempotent return for key={}", request.idempotencyKey());
            return transactionMapper.toResponse(existing.get());
        }

        // Resolve wallet
        Wallet wallet = walletRepository.findById(request.walletId())
                .orElseThrow(() -> new WalletNotFoundException(request.walletId()));

        // Build transaction entity (status=PENDING)
        Transaction transaction = transactionMapper.toEntity(request);

        // Currency validation
        if (!wallet.getCurrency().equals(request.currency())) {
            log.warn("Currency mismatch: wallet={}, request={}", wallet.getCurrency(), request.currency());
            transaction.setStatus(TransactionStatus.FAILED);
            transaction.setFailureReason(
                    String.format("Currency mismatch: wallet currency is %s but transaction currency is %s",
                            wallet.getCurrency(), request.currency()));
            return saveAndReturn(transaction);
        }

        // For DEBIT: check balance
        if (request.type() == TransactionType.DEBIT) {
            BigDecimal currentBalance = walletService.computeBalance(wallet.getId());
            if (currentBalance.compareTo(request.amount()) < 0) {
                log.warn("Insufficient funds: balance={}, requested={}", currentBalance, request.amount());
                transaction.setStatus(TransactionStatus.FAILED);
                transaction.setFailureReason(
                        String.format("Insufficient funds: available balance is %s but requested amount is %s",
                                currentBalance, request.amount()));
                return saveAndReturn(transaction);
            }
        }

        // Reserve idempotency slot — throws DataIntegrityViolationException on duplicate key race
        try {
            transaction = saveWithIdempotencyGuard(transaction);
        } catch (DataIntegrityViolationException ex) {
            log.warn("DataIntegrityViolation on idempotencyKey={}, fetching existing", request.idempotencyKey());
            return transactionMapper.toResponse(
                    transactionRepository.findByIdempotencyKey(request.idempotencyKey())
                            .orElseThrow(() -> new IllegalStateException("Expected transaction not found after constraint violation")));
        }

        transaction.setStatus(TransactionStatus.COMPLETED);
        transaction.setCompletedAt(LocalDateTime.now());

        BigDecimal currentBalance = walletService.computeBalance(wallet.getId());
        BigDecimal runningBalance = request.type() == TransactionType.CREDIT
                ? currentBalance.add(request.amount())
                : currentBalance.subtract(request.amount());

        LedgerEntry entry = LedgerEntry.builder()
                .transactionId(transaction.getId())
                .walletId(wallet.getId())
                .type(request.type())
                .amount(request.amount())
                .runningBalance(runningBalance)
                .build();

        // Save COMPLETED transaction first, then record the immutable ledger entry
        transaction = transactionRepository.save(transaction);
        ledgerEntryRepository.save(entry);

        log.info("Transaction id={} completed, runningBalance={}", transaction.getId(), runningBalance);
        return transactionMapper.toResponse(transaction);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(UUID transactionId) {
        log.info("Fetching transaction id={}", transactionId);
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));
        return transactionMapper.toResponse(transaction);
    }

    private TransactionResponse saveAndReturn(Transaction transaction) {
        Transaction saved = transactionRepository.save(transaction);
        return transactionMapper.toResponse(saved);
    }

    private Transaction saveWithIdempotencyGuard(Transaction transaction) {
        return transactionRepository.saveAndFlush(transaction);
    }
}
