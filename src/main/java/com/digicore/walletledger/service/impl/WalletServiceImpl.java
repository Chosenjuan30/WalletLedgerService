package com.digicore.walletledger.service.impl;

import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.request.CreateWalletRequest;
import com.digicore.walletledger.dto.response.WalletResponse;
import com.digicore.walletledger.enums.TransactionType;
import com.digicore.walletledger.exception.WalletNotFoundException;
import com.digicore.walletledger.mapper.WalletMapper;
import com.digicore.walletledger.repository.LedgerEntryRepository;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Slf4j
@Service
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final WalletMapper walletMapper;

    public WalletServiceImpl(WalletRepository walletRepository,
                              LedgerEntryRepository ledgerEntryRepository,
                              WalletMapper walletMapper) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.walletMapper = walletMapper;
    }

    @Override
    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {
        log.info("Creating wallet for ownerId={}, currency={}", request.ownerId(), request.currency());
        Wallet wallet = walletMapper.toEntity(request);
        wallet = walletRepository.save(wallet);
        log.info("Wallet created with id={}", wallet.getId());
        return walletMapper.toResponse(wallet, BigDecimal.ZERO);
    }

    @Override
    @Transactional(readOnly = true)
    public WalletResponse getWallet(UUID walletId) {
        log.info("Fetching wallet id={}", walletId);
        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId));
        BigDecimal balance = computeBalance(walletId);
        log.info("Wallet id={} balance={}", walletId, balance);
        return walletMapper.toResponse(wallet, balance);
    }

    /**
     * Balance is NEVER stored — always derived from the ledger.
     * balance = SUM(CREDIT amounts) - SUM(DEBIT amounts) across all completed entries.
     */
    public BigDecimal computeBalance(UUID walletId) {
        BigDecimal totalCredits = ledgerEntryRepository
                .sumAmountByWalletIdAndType(walletId, TransactionType.CREDIT);
        BigDecimal totalDebits = ledgerEntryRepository
                .sumAmountByWalletIdAndType(walletId, TransactionType.DEBIT);
        return totalCredits.subtract(totalDebits);
    }
}
