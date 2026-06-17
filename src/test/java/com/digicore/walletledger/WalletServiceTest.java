package com.digicore.walletledger;

import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.request.CreateWalletRequest;
import com.digicore.walletledger.dto.response.WalletResponse;
import com.digicore.walletledger.enums.Currency;
import com.digicore.walletledger.enums.TransactionType;
import com.digicore.walletledger.exception.WalletNotFoundException;
import com.digicore.walletledger.mapper.WalletMapper;
import com.digicore.walletledger.repository.LedgerEntryRepository;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.impl.WalletServiceImpl;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private WalletMapper walletMapper;

    @InjectMocks
    private WalletServiceImpl walletService;

    private Validator validator;

    @BeforeEach
    void setUp() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    // ───────── Test 1: Create wallet successfully ─────────

    @Test
    @DisplayName("1. Create wallet successfully")
    void createWallet_success() {
        CreateWalletRequest request = new CreateWalletRequest("owner-123", Currency.NGN);

        Wallet walletEntity = Wallet.builder()
                .ownerId("owner-123")
                .currency(Currency.NGN)
                .build();

        Wallet savedWallet = Wallet.builder()
                .id(UUID.randomUUID())
                .ownerId("owner-123")
                .currency(Currency.NGN)
                .createdAt(LocalDateTime.now())
                .build();

        WalletResponse expectedResponse = new WalletResponse(
                savedWallet.getId(), "owner-123", Currency.NGN, BigDecimal.ZERO, savedWallet.getCreatedAt());

        when(walletMapper.toEntity(request)).thenReturn(walletEntity);
        when(walletRepository.save(walletEntity)).thenReturn(savedWallet);
        when(walletMapper.toResponse(savedWallet, BigDecimal.ZERO)).thenReturn(expectedResponse);

        WalletResponse result = walletService.createWallet(request);

        assertThat(result).isNotNull();
        assertThat(result.ownerId()).isEqualTo("owner-123");
        assertThat(result.currency()).isEqualTo(Currency.NGN);
        assertThat(result.balance()).isEqualByComparingTo(BigDecimal.ZERO);

        verify(walletRepository).save(walletEntity);
    }

    // ───────── Test 2: Create wallet with blank ownerId fails validation ─────────

    @Test
    @DisplayName("2. Create wallet with blank ownerId fails Bean Validation")
    void createWallet_blankOwnerId_fails() {
        CreateWalletRequest emptyOwner = new CreateWalletRequest("", Currency.NGN);
        Set<ConstraintViolation<CreateWalletRequest>> emptyViolations = validator.validate(emptyOwner);
        assertThat(emptyViolations).isNotEmpty();
        assertThat(emptyViolations).anyMatch(v -> v.getPropertyPath().toString().equals("ownerId"));

        CreateWalletRequest blankOwner = new CreateWalletRequest("   ", Currency.USD);
        Set<ConstraintViolation<CreateWalletRequest>> blankViolations = validator.validate(blankOwner);
        assertThat(blankViolations).isNotEmpty();
        assertThat(blankViolations).anyMatch(v -> v.getPropertyPath().toString().equals("ownerId"));

        verifyNoInteractions(walletRepository);
    }

    // ───────── Test 3: Get wallet balance — correct computed balance ─────────

    @Test
    @DisplayName("3. Get wallet balance — returns correct computed balance from ledger entries")
    void getWallet_returnsCorrectBalance() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = Wallet.builder()
                .id(walletId)
                .ownerId("owner-456")
                .currency(Currency.NGN)
                .createdAt(LocalDateTime.now())
                .build();

        BigDecimal totalCredits = new BigDecimal("500.00");
        BigDecimal totalDebits = new BigDecimal("200.00");
        BigDecimal expectedBalance = new BigDecimal("300.00");

        WalletResponse expectedResponse = new WalletResponse(
                walletId, "owner-456", Currency.NGN, expectedBalance, wallet.getCreatedAt());

        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(ledgerEntryRepository.sumAmountByWalletIdAndType(walletId, TransactionType.CREDIT))
                .thenReturn(totalCredits);
        when(ledgerEntryRepository.sumAmountByWalletIdAndType(walletId, TransactionType.DEBIT))
                .thenReturn(totalDebits);
        when(walletMapper.toResponse(wallet, expectedBalance)).thenReturn(expectedResponse);

        WalletResponse result = walletService.getWallet(walletId);

        assertThat(result.balance()).isEqualByComparingTo(expectedBalance);
        verify(ledgerEntryRepository).sumAmountByWalletIdAndType(walletId, TransactionType.CREDIT);
        verify(ledgerEntryRepository).sumAmountByWalletIdAndType(walletId, TransactionType.DEBIT);
    }

    // ───────── Test 4: Get wallet balance — returns zero when no entries ─────────

    @Test
    @DisplayName("4. Get wallet balance — returns zero when no ledger entries exist")
    void getWallet_zeroBalanceWhenNoEntries() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = Wallet.builder()
                .id(walletId)
                .ownerId("owner-789")
                .currency(Currency.GBP)
                .createdAt(LocalDateTime.now())
                .build();

        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(ledgerEntryRepository.sumAmountByWalletIdAndType(walletId, TransactionType.CREDIT))
                .thenReturn(BigDecimal.ZERO);
        when(ledgerEntryRepository.sumAmountByWalletIdAndType(walletId, TransactionType.DEBIT))
                .thenReturn(BigDecimal.ZERO);
        when(walletMapper.toResponse(wallet, BigDecimal.ZERO))
                .thenReturn(new WalletResponse(walletId, "owner-789", Currency.GBP,
                        BigDecimal.ZERO, wallet.getCreatedAt()));

        WalletResponse result = walletService.getWallet(walletId);

        assertThat(result.balance()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // ───────── Test 5: Get wallet not found ─────────

    @Test
    @DisplayName("5. Get wallet not found — throws WalletNotFoundException")
    void getWallet_notFound_throwsException() {
        UUID walletId = UUID.randomUUID();
        when(walletRepository.findById(walletId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> walletService.getWallet(walletId))
                .isInstanceOf(WalletNotFoundException.class)
                .hasMessageContaining(walletId.toString());

        verify(walletRepository).findById(walletId);
    }
}
