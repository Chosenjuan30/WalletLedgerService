package com.digicore.walletledger.controller;

import com.digicore.walletledger.dto.request.CreateWalletRequest;
import com.digicore.walletledger.dto.response.LedgerEntryResponse;
import com.digicore.walletledger.dto.response.WalletResponse;
import com.digicore.walletledger.service.LedgerEntryService;
import com.digicore.walletledger.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/wallets")
@Tag(name = "Wallets", description = "Wallet management endpoints. Balance is always computed from ledger entries — it is never stored directly on the wallet.")
public class WalletController {

    private final WalletService walletService;
    private final LedgerEntryService ledgerEntryService;

    public WalletController(WalletService walletService, LedgerEntryService ledgerEntryService) {
        this.walletService = walletService;
        this.ledgerEntryService = ledgerEntryService;
    }

    @PostMapping
    @Operation(
            summary = "Create a new wallet",
            description = "Creates a wallet for the given owner in the specified currency. " +
                    "The returned balance will always be 0.00 at creation time."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Wallet created successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request — ownerId blank or currency missing")
    })
    public ResponseEntity<WalletResponse> createWallet(@Valid @RequestBody CreateWalletRequest request) {
        WalletResponse response = walletService.createWallet(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get wallet by ID",
            description = "Returns the wallet details including the computed balance. " +
                    "Balance = SUM(CREDIT ledger entries) - SUM(DEBIT ledger entries). " +
                    "Only COMPLETED transactions contribute to the balance."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Wallet found"),
            @ApiResponse(responseCode = "404", description = "Wallet not found")
    })
    public ResponseEntity<WalletResponse> getWallet(@PathVariable UUID id) {
        return ResponseEntity.ok(walletService.getWallet(id));
    }

    @GetMapping("/{id}/statement")
    @Operation(
            summary = "Get wallet statement",
            description = "Returns all ledger entries for the wallet in chronological order. " +
                    "Each entry includes the running balance after the entry was applied. " +
                    "Ledger entries are immutable — they are never updated or deleted."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statement retrieved"),
            @ApiResponse(responseCode = "404", description = "Wallet not found")
    })
    public ResponseEntity<List<LedgerEntryResponse>> getStatement(@PathVariable UUID id) {
        return ResponseEntity.ok(ledgerEntryService.getStatement(id));
    }
}
