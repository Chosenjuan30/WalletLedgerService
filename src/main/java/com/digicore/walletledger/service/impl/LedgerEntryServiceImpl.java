package com.digicore.walletledger.service.impl;

import com.digicore.walletledger.domain.LedgerEntry;
import com.digicore.walletledger.dto.response.LedgerEntryResponse;
import com.digicore.walletledger.exception.WalletNotFoundException;
import com.digicore.walletledger.mapper.LedgerEntryMapper;
import com.digicore.walletledger.repository.LedgerEntryRepository;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.LedgerEntryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class LedgerEntryServiceImpl implements LedgerEntryService {

    private final LedgerEntryRepository ledgerEntryRepository;
    private final WalletRepository walletRepository;
    private final LedgerEntryMapper ledgerEntryMapper;

    public LedgerEntryServiceImpl(LedgerEntryRepository ledgerEntryRepository,
                                   WalletRepository walletRepository,
                                   LedgerEntryMapper ledgerEntryMapper) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.walletRepository = walletRepository;
        this.ledgerEntryMapper = ledgerEntryMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getStatement(UUID walletId) {
        log.info("Fetching statement for walletId={}", walletId);

        // Validate wallet exists
        walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId));

        List<LedgerEntry> entries = ledgerEntryRepository.findByWalletIdOrderByCreatedAtAsc(walletId);
        log.info("Found {} ledger entries for walletId={}", entries.size(), walletId);

        return entries.stream()
                .map(ledgerEntryMapper::toResponse)
                .collect(Collectors.toList());
    }
}
