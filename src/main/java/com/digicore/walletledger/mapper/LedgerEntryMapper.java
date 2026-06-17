package com.digicore.walletledger.mapper;

import com.digicore.walletledger.domain.LedgerEntry;
import com.digicore.walletledger.dto.response.LedgerEntryResponse;
import org.springframework.stereotype.Component;

@Component
public class LedgerEntryMapper {

    public LedgerEntryResponse toResponse(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getTransactionId(),
                entry.getWalletId(),
                entry.getType(),
                entry.getAmount(),
                entry.getRunningBalance(),
                entry.getCreatedAt()
        );
    }
}
