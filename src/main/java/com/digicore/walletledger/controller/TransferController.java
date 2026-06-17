package com.digicore.walletledger.controller;

import com.digicore.walletledger.dto.request.TransferRequest;
import com.digicore.walletledger.dto.response.TransferResponse;
import com.digicore.walletledger.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/transfers")
@Tag(name = "Transfers", description = "Atomic inter-wallet transfer endpoint. " +
        "The debit of the source and credit of the destination are performed in a single database transaction. " +
        "If either side fails, both are rolled back.")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    @Operation(
            summary = "Transfer funds between wallets",
            description = """
                    Atomically debit the source wallet and credit the destination wallet.

                    Rules:
                    - Both wallets must exist.
                    - Source must have sufficient balance.
                    - The operation is wrapped in a single @Transactional — if either leg fails, both roll back.
                    - The idempotencyKey is split into '<key>-debit' and '<key>-credit' for the two transactions.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transfer completed — both debit and credit transactions returned"),
            @ApiResponse(responseCode = "400", description = "Invalid request payload"),
            @ApiResponse(responseCode = "404", description = "Source or destination wallet not found"),
            @ApiResponse(responseCode = "422", description = "Insufficient funds in source wallet")
    })
    public ResponseEntity<TransferResponse> transfer(@Valid @RequestBody TransferRequest request) {
        TransferResponse response = transferService.transfer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
