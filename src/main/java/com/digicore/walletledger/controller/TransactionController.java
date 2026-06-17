package com.digicore.walletledger.controller;

import com.digicore.walletledger.dto.request.CreateTransactionRequest;
import com.digicore.walletledger.dto.response.TransactionResponse;
import com.digicore.walletledger.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/transactions")
@Tag(name = "Transactions", description = """
        Transaction management.

        Lifecycle: PENDING → COMPLETED (ledger entry created) or PENDING → FAILED (no ledger entry, failureReason set).

        Idempotency: Submitting the same idempotencyKey twice returns the original transaction without side effects.

        Balance derivation: A CREDIT increases the computed wallet balance; a DEBIT decreases it.
        Only COMPLETED transactions are reflected in the balance.
        """)
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    @Operation(
            summary = "Submit a transaction",
            description = """
                    Submit a CREDIT or DEBIT transaction against a wallet.

                    Rules:
                    - If idempotencyKey already exists, the original transaction is returned (idempotent).
                    - Currency must match the wallet's currency, otherwise status=FAILED.
                    - DEBIT requires sufficient balance, otherwise status=FAILED with failureReason.
                    - On success, status=COMPLETED and a ledger entry is created.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transaction submitted (check status field — may be COMPLETED or FAILED)"),
            @ApiResponse(responseCode = "400", description = "Invalid request payload"),
            @ApiResponse(responseCode = "404", description = "Wallet not found")
    })
    public ResponseEntity<TransactionResponse> submitTransaction(
            @Valid @RequestBody CreateTransactionRequest request) {
        TransactionResponse response = transactionService.submitTransaction(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get transaction by ID",
            description = "Retrieve the full details of a transaction including its current status, " +
                    "failureReason (if FAILED), and completedAt timestamp (if COMPLETED)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction found"),
            @ApiResponse(responseCode = "404", description = "Transaction not found")
    })
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.getTransaction(id));
    }
}
