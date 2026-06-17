package com.digicore.walletledger;

import com.digicore.walletledger.domain.LedgerEntry;
import com.digicore.walletledger.domain.Transaction;
import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.request.CreateTransactionRequest;
import com.digicore.walletledger.dto.response.TransactionResponse;
import com.digicore.walletledger.enums.Currency;
import com.digicore.walletledger.enums.TransactionStatus;
import com.digicore.walletledger.enums.TransactionType;
import com.digicore.walletledger.mapper.TransactionMapper;
import com.digicore.walletledger.repository.LedgerEntryRepository;
import com.digicore.walletledger.repository.TransactionRepository;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.WalletService;
import com.digicore.walletledger.service.impl.TransactionServiceImpl;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private TransactionMapper transactionMapper;

    @Mock
    private WalletService walletService;

    @InjectMocks
    private TransactionServiceImpl transactionService;

    private Validator validator;

    @BeforeEach
    void setUp() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    // ───────── helpers ─────────

    private Wallet buildWallet(UUID id, Currency currency) {
        return Wallet.builder()
                .id(id)
                .ownerId("owner-1")
                .currency(currency)
                .createdAt(LocalDateTime.now())
                .build();
    }

    private Transaction buildTransaction(UUID id, TransactionStatus status,
                                          TransactionType type, BigDecimal amount) {
        return Transaction.builder()
                .id(id)
                .idempotencyKey("key-" + id)
                .type(type)
                .walletId(UUID.randomUUID())
                .amount(amount)
                .currency(Currency.NGN)
                .status(status)
                .createdAt(LocalDateTime.now())
                .build();
    }

    private TransactionResponse buildResponse(Transaction tx) {
        return new TransactionResponse(
                tx.getId(), tx.getIdempotencyKey(), tx.getType(),
                tx.getWalletId(), tx.getAmount(), tx.getCurrency(),
                tx.getStatus(), tx.getFailureReason(), tx.getCreatedAt(), tx.getCompletedAt());
    }

    // ───────── Test 1: CREDIT transaction creates ledger entry, status COMPLETED ─────────

    @Test
    @DisplayName("1. CREDIT transaction creates ledger entry and sets status COMPLETED")
    void submitTransaction_credit_completed() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = buildWallet(walletId, Currency.NGN);

        CreateTransactionRequest request = new CreateTransactionRequest(
                "idem-1", TransactionType.CREDIT, walletId,
                new BigDecimal("100.00"), Currency.NGN);

        Transaction pendingTx = buildTransaction(UUID.randomUUID(), TransactionStatus.PENDING,
                TransactionType.CREDIT, new BigDecimal("100.00"));
        pendingTx.setWalletId(walletId);

        Transaction completedTx = buildTransaction(pendingTx.getId(), TransactionStatus.COMPLETED,
                TransactionType.CREDIT, new BigDecimal("100.00"));
        completedTx.setWalletId(walletId);
        completedTx.setCompletedAt(LocalDateTime.now());

        TransactionResponse expectedResponse = buildResponse(completedTx);

        when(transactionRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.empty());
        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(transactionMapper.toEntity(request)).thenReturn(pendingTx);
        when(transactionRepository.saveAndFlush(pendingTx)).thenReturn(pendingTx);
        when(walletService.computeBalance(walletId)).thenReturn(BigDecimal.ZERO);
        when(ledgerEntryRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(pendingTx)).thenReturn(completedTx);
        when(transactionMapper.toResponse(completedTx)).thenReturn(expectedResponse);

        TransactionResponse result = transactionService.submitTransaction(request);

        assertThat(result.status()).isEqualTo(TransactionStatus.COMPLETED);
        verify(ledgerEntryRepository).save(any(LedgerEntry.class));

        ArgumentCaptor<LedgerEntry> entryCaptor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerEntryRepository).save(entryCaptor.capture());
        LedgerEntry savedEntry = entryCaptor.getValue();
        assertThat(savedEntry.getType()).isEqualTo(TransactionType.CREDIT);
        assertThat(savedEntry.getAmount()).isEqualByComparingTo("100.00");
        assertThat(savedEntry.getRunningBalance()).isEqualByComparingTo("100.00"); // 0 + 100
    }

    // ───────── Test 2: DEBIT with sufficient funds, status COMPLETED ─────────

    @Test
    @DisplayName("2. DEBIT with sufficient funds creates ledger entry and sets status COMPLETED")
    void submitTransaction_debit_sufficientFunds_completed() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = buildWallet(walletId, Currency.NGN);

        CreateTransactionRequest request = new CreateTransactionRequest(
                "idem-2", TransactionType.DEBIT, walletId,
                new BigDecimal("50.00"), Currency.NGN);

        Transaction pendingTx = buildTransaction(UUID.randomUUID(), TransactionStatus.PENDING,
                TransactionType.DEBIT, new BigDecimal("50.00"));
        pendingTx.setWalletId(walletId);

        Transaction completedTx = buildTransaction(pendingTx.getId(), TransactionStatus.COMPLETED,
                TransactionType.DEBIT, new BigDecimal("50.00"));
        completedTx.setWalletId(walletId);
        completedTx.setCompletedAt(LocalDateTime.now());

        TransactionResponse expectedResponse = buildResponse(completedTx);

        when(transactionRepository.findByIdempotencyKey("idem-2")).thenReturn(Optional.empty());
        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(transactionMapper.toEntity(request)).thenReturn(pendingTx);
        // balance check
        when(walletService.computeBalance(walletId)).thenReturn(new BigDecimal("200.00"));
        when(transactionRepository.saveAndFlush(pendingTx)).thenReturn(pendingTx);
        when(ledgerEntryRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(pendingTx)).thenReturn(completedTx);
        when(transactionMapper.toResponse(completedTx)).thenReturn(expectedResponse);

        TransactionResponse result = transactionService.submitTransaction(request);

        assertThat(result.status()).isEqualTo(TransactionStatus.COMPLETED);
        verify(ledgerEntryRepository).save(any(LedgerEntry.class));
    }

    // ───────── Test 3: DEBIT with insufficient funds, status FAILED ─────────

    @Test
    @DisplayName("3. DEBIT with insufficient funds sets status FAILED with failureReason, no ledger entry created")
    void submitTransaction_debit_insufficientFunds_failed() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = buildWallet(walletId, Currency.NGN);

        CreateTransactionRequest request = new CreateTransactionRequest(
                "idem-3", TransactionType.DEBIT, walletId,
                new BigDecimal("500.00"), Currency.NGN);

        Transaction pendingTx = Transaction.builder()
                .id(UUID.randomUUID())
                .idempotencyKey("idem-3")
                .type(TransactionType.DEBIT)
                .walletId(walletId)
                .amount(new BigDecimal("500.00"))
                .currency(Currency.NGN)
                .status(TransactionStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();

        Transaction failedTx = Transaction.builder()
                .id(pendingTx.getId())
                .idempotencyKey("idem-3")
                .type(TransactionType.DEBIT)
                .walletId(walletId)
                .amount(new BigDecimal("500.00"))
                .currency(Currency.NGN)
                .status(TransactionStatus.FAILED)
                .failureReason("Insufficient funds: available balance is 100.00 but requested amount is 500.00")
                .createdAt(LocalDateTime.now())
                .build();

        TransactionResponse failedResponse = buildResponse(failedTx);

        when(transactionRepository.findByIdempotencyKey("idem-3")).thenReturn(Optional.empty());
        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(transactionMapper.toEntity(request)).thenReturn(pendingTx);
        when(walletService.computeBalance(walletId)).thenReturn(new BigDecimal("100.00"));
        when(transactionRepository.save(pendingTx)).thenReturn(failedTx);
        when(transactionMapper.toResponse(failedTx)).thenReturn(failedResponse);

        TransactionResponse result = transactionService.submitTransaction(request);

        assertThat(result.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(result.failureReason()).isNotBlank();
        // No ledger entry should have been created
        verify(ledgerEntryRepository, never()).save(any());
    }

    // ───────── Test 4: Currency mismatch sets status FAILED ─────────

    @Test
    @DisplayName("4. Currency mismatch sets status FAILED with failureReason")
    void submitTransaction_currencyMismatch_failed() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = buildWallet(walletId, Currency.NGN);  // wallet is NGN

        CreateTransactionRequest request = new CreateTransactionRequest(
                "idem-4", TransactionType.CREDIT, walletId,
                new BigDecimal("100.00"), Currency.USD);  // request is USD

        Transaction pendingTx = Transaction.builder()
                .id(UUID.randomUUID())
                .idempotencyKey("idem-4")
                .type(TransactionType.CREDIT)
                .walletId(walletId)
                .amount(new BigDecimal("100.00"))
                .currency(Currency.USD)
                .status(TransactionStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();

        Transaction failedTx = Transaction.builder()
                .id(pendingTx.getId())
                .idempotencyKey("idem-4")
                .type(TransactionType.CREDIT)
                .walletId(walletId)
                .amount(new BigDecimal("100.00"))
                .currency(Currency.USD)
                .status(TransactionStatus.FAILED)
                .failureReason("Currency mismatch: wallet currency is NGN but transaction currency is USD")
                .createdAt(LocalDateTime.now())
                .build();

        TransactionResponse failedResponse = buildResponse(failedTx);

        when(transactionRepository.findByIdempotencyKey("idem-4")).thenReturn(Optional.empty());
        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(transactionMapper.toEntity(request)).thenReturn(pendingTx);
        when(transactionRepository.save(pendingTx)).thenReturn(failedTx);
        when(transactionMapper.toResponse(failedTx)).thenReturn(failedResponse);

        TransactionResponse result = transactionService.submitTransaction(request);

        assertThat(result.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(result.failureReason()).contains("Currency mismatch");
        verify(ledgerEntryRepository, never()).save(any());
    }

    // ───────── Test 5: Duplicate idempotencyKey returns original ─────────

    @Test
    @DisplayName("5. Duplicate idempotencyKey returns original transaction")
    void submitTransaction_duplicateIdempotencyKey_returnsOriginal() {
        UUID walletId = UUID.randomUUID();

        CreateTransactionRequest request = new CreateTransactionRequest(
                "idem-dup", TransactionType.CREDIT, walletId,
                new BigDecimal("100.00"), Currency.NGN);

        Transaction existingTx = buildTransaction(UUID.randomUUID(), TransactionStatus.COMPLETED,
                TransactionType.CREDIT, new BigDecimal("100.00"));
        existingTx.setIdempotencyKey("idem-dup");

        TransactionResponse existingResponse = buildResponse(existingTx);

        when(transactionRepository.findByIdempotencyKey("idem-dup"))
                .thenReturn(Optional.of(existingTx));
        when(transactionMapper.toResponse(existingTx)).thenReturn(existingResponse);

        TransactionResponse result = transactionService.submitTransaction(request);

        assertThat(result.id()).isEqualTo(existingTx.getId());
        assertThat(result.status()).isEqualTo(TransactionStatus.COMPLETED);
        // Wallet and ledger should NOT be touched
        verify(walletRepository, never()).findById(any());
        verify(ledgerEntryRepository, never()).save(any());
    }

    // ───────── Test 6: Negative amount rejected ─────────

    @Test
    @DisplayName("6. Amount validation — negative amount rejected by Bean Validation")
    void createTransactionRequest_negativeAmount_failsValidation() {
        CreateTransactionRequest request = new CreateTransactionRequest(
                "idem-neg", TransactionType.CREDIT, UUID.randomUUID(),
                new BigDecimal("-50.00"), Currency.NGN);

        Set<ConstraintViolation<CreateTransactionRequest>> violations = validator.validate(request);

        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("amount"));
    }

    // ───────── Test 7: More than 2 decimal places rejected ─────────

    @Test
    @DisplayName("7. Amount validation — more than 2 decimal places rejected by Bean Validation")
    void createTransactionRequest_tooManyDecimalPlaces_failsValidation() {
        CreateTransactionRequest request = new CreateTransactionRequest(
                "idem-dec", TransactionType.CREDIT, UUID.randomUUID(),
                new BigDecimal("50.123"), Currency.NGN);

        Set<ConstraintViolation<CreateTransactionRequest>> violations = validator.validate(request);

        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("amount"));
    }
}
