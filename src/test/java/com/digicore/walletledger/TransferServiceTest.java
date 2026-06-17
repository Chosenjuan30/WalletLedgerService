package com.digicore.walletledger;

import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.request.CreateTransactionRequest;
import com.digicore.walletledger.dto.request.TransferRequest;
import com.digicore.walletledger.dto.response.TransactionResponse;
import com.digicore.walletledger.dto.response.TransferResponse;
import com.digicore.walletledger.enums.Currency;
import com.digicore.walletledger.enums.TransactionStatus;
import com.digicore.walletledger.enums.TransactionType;
import com.digicore.walletledger.exception.InsufficientFundsException;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.TransactionService;
import com.digicore.walletledger.service.WalletService;
import com.digicore.walletledger.service.impl.TransferServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private TransactionService transactionService;

    @Mock
    private WalletService walletService;

    @Mock
    private WalletRepository walletRepository;

    @InjectMocks
    private TransferServiceImpl transferService;

    // ───────── helpers ─────────

    private Wallet buildWallet(UUID id, Currency currency) {
        return Wallet.builder()
                .id(id).ownerId("owner").currency(currency)
                .createdAt(LocalDateTime.now()).build();
    }

    private TransactionResponse buildTxResponse(UUID txId, TransactionType type,
                                                  UUID walletId, BigDecimal amount,
                                                  TransactionStatus status) {
        return new TransactionResponse(
                txId, "key", type, walletId, amount, Currency.NGN,
                status, null, LocalDateTime.now(),
                status == TransactionStatus.COMPLETED ? LocalDateTime.now() : null);
    }

    // ───────── Test 1: Successful transfer ─────────

    @Test
    @DisplayName("1. Successful transfer debits source and credits destination atomically")
    void transfer_success_debitsSourceAndCreditsDestination() {
        UUID srcId = UUID.randomUUID();
        UUID dstId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("100.00");

        Wallet srcWallet = buildWallet(srcId, Currency.NGN);
        Wallet dstWallet = buildWallet(dstId, Currency.NGN);

        TransferRequest request = new TransferRequest("idem-transfer", srcId, dstId, amount);

        TransactionResponse debitResponse = buildTxResponse(
                UUID.randomUUID(), TransactionType.DEBIT, srcId, amount, TransactionStatus.COMPLETED);
        TransactionResponse creditResponse = buildTxResponse(
                UUID.randomUUID(), TransactionType.CREDIT, dstId, amount, TransactionStatus.COMPLETED);

        when(walletRepository.findById(srcId)).thenReturn(Optional.of(srcWallet));
        when(walletRepository.findById(dstId)).thenReturn(Optional.of(dstWallet));
        when(walletService.computeBalance(srcId)).thenReturn(new BigDecimal("500.00"));
        when(transactionService.submitTransaction(any(CreateTransactionRequest.class)))
                .thenReturn(debitResponse)   // first call → debit
                .thenReturn(creditResponse); // second call → credit

        TransferResponse result = transferService.transfer(request);

        assertThat(result).isNotNull();
        assertThat(result.debitTransaction().status()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(result.creditTransaction().status()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(result.debitTransaction().type()).isEqualTo(TransactionType.DEBIT);
        assertThat(result.creditTransaction().type()).isEqualTo(TransactionType.CREDIT);

        // Verify two transaction submissions happened
        verify(transactionService, times(2)).submitTransaction(any(CreateTransactionRequest.class));
    }

    // ───────── Test 2: Insufficient source funds fails both sides ─────────

    @Test
    @DisplayName("2. Transfer with insufficient source funds throws InsufficientFundsException (both roll back)")
    void transfer_insufficientSourceFunds_throws() {
        UUID srcId = UUID.randomUUID();
        UUID dstId = UUID.randomUUID();
        BigDecimal amount = new BigDecimal("1000.00");

        Wallet srcWallet = buildWallet(srcId, Currency.NGN);
        Wallet dstWallet = buildWallet(dstId, Currency.NGN);

        TransferRequest request = new TransferRequest("idem-fail", srcId, dstId, amount);

        when(walletRepository.findById(srcId)).thenReturn(Optional.of(srcWallet));
        when(walletRepository.findById(dstId)).thenReturn(Optional.of(dstWallet));
        when(walletService.computeBalance(srcId)).thenReturn(new BigDecimal("200.00")); // balance < amount

        assertThatThrownBy(() -> transferService.transfer(request))
                .isInstanceOf(InsufficientFundsException.class)
                .hasMessageContaining("insufficient funds");

        // No transactions should have been submitted
        verify(transactionService, never()).submitTransaction(any());
    }
}
