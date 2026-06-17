package com.digicore.walletledger.service;

import com.digicore.walletledger.dto.response.LedgerEntryResponse;

import java.util.List;
import java.util.UUID;

public interface LedgerEntryService {

    List<LedgerEntryResponse> getStatement(UUID walletId);
}
