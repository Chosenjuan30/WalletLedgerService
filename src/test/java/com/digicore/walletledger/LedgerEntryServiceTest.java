package com.digicore.walletledger;

import com.digicore.walletledger.domain.LedgerEntry;
import com.digicore.walletledger.domain.Wallet;
import com.digicore.walletledger.dto.response.LedgerEntryResponse;
import com.digicore.walletledger.enums.Currency;
import com.digicore.walletledger.enums.TransactionType;
import com.digicore.walletledger.exception.WalletNotFoundException;
import com.digicore.walletledger.mapper.LedgerEntryMapper;
import com.digicore.walletledger.repository.LedgerEntryRepository;
import com.digicore.walletledger.repository.WalletRepository;
import com.digicore.walletledger.service.impl.LedgerEntryServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LedgerEntryServiceTest {

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerEntryMapper ledgerEntryMapper;

    @InjectMocks
    private LedgerEntryServiceImpl ledgerEntryService;

    // ───────── Test 1: Statement returns entries in chronological order ─────────

    @Test
    @DisplayName("1. Statement returns entries in chronological order")
    void getStatement_returnsEntriesInChronologicalOrder() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = Wallet.builder()
                .id(walletId).ownerId("owner-1").currency(Currency.NGN)
                .createdAt(LocalDateTime.now()).build();

        LocalDateTime t1 = LocalDateTime.of(2024, 1, 1, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2024, 1, 1, 11, 0);
        LocalDateTime t3 = LocalDateTime.of(2024, 1, 1, 12, 0);

        LedgerEntry e1 = buildEntry(walletId, TransactionType.CREDIT, "100.00", "100.00", t1);
        LedgerEntry e2 = buildEntry(walletId, TransactionType.CREDIT, "50.00", "150.00", t2);
        LedgerEntry e3 = buildEntry(walletId, TransactionType.DEBIT, "30.00", "120.00", t3);

        LedgerEntryResponse r1 = toResponse(e1);
        LedgerEntryResponse r2 = toResponse(e2);
        LedgerEntryResponse r3 = toResponse(e3);

        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(ledgerEntryRepository.findByWalletIdOrderByCreatedAtAsc(walletId))
                .thenReturn(List.of(e1, e2, e3));
        when(ledgerEntryMapper.toResponse(e1)).thenReturn(r1);
        when(ledgerEntryMapper.toResponse(e2)).thenReturn(r2);
        when(ledgerEntryMapper.toResponse(e3)).thenReturn(r3);

        List<LedgerEntryResponse> result = ledgerEntryService.getStatement(walletId);

        assertThat(result).hasSize(3);
        // Verify chronological order via createdAt
        assertThat(result.get(0).createdAt()).isEqualTo(t1);
        assertThat(result.get(1).createdAt()).isEqualTo(t2);
        assertThat(result.get(2).createdAt()).isEqualTo(t3);

        verify(ledgerEntryRepository).findByWalletIdOrderByCreatedAtAsc(walletId);
    }

    // ───────── Test 2: Running balance correctly calculated per entry ─────────

    @Test
    @DisplayName("2. Running balance is correctly calculated per entry")
    void getStatement_runningBalanceCorrectlyCalculatedPerEntry() {
        UUID walletId = UUID.randomUUID();
        Wallet wallet = Wallet.builder()
                .id(walletId).ownerId("owner-2").currency(Currency.NGN)
                .createdAt(LocalDateTime.now()).build();

        LocalDateTime now = LocalDateTime.now();

        // Sequence: CREDIT 200 → balance 200, DEBIT 80 → balance 120, CREDIT 50 → balance 170
        LedgerEntry e1 = buildEntry(walletId, TransactionType.CREDIT, "200.00", "200.00", now);
        LedgerEntry e2 = buildEntry(walletId, TransactionType.DEBIT, "80.00", "120.00", now.plusMinutes(1));
        LedgerEntry e3 = buildEntry(walletId, TransactionType.CREDIT, "50.00", "170.00", now.plusMinutes(2));

        LedgerEntryResponse r1 = toResponse(e1);
        LedgerEntryResponse r2 = toResponse(e2);
        LedgerEntryResponse r3 = toResponse(e3);

        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(ledgerEntryRepository.findByWalletIdOrderByCreatedAtAsc(walletId))
                .thenReturn(List.of(e1, e2, e3));
        when(ledgerEntryMapper.toResponse(e1)).thenReturn(r1);
        when(ledgerEntryMapper.toResponse(e2)).thenReturn(r2);
        when(ledgerEntryMapper.toResponse(e3)).thenReturn(r3);

        List<LedgerEntryResponse> result = ledgerEntryService.getStatement(walletId);

        assertThat(result).hasSize(3);
        assertThat(result.get(0).runningBalance()).isEqualByComparingTo("200.00");
        assertThat(result.get(1).runningBalance()).isEqualByComparingTo("120.00");
        assertThat(result.get(2).runningBalance()).isEqualByComparingTo("170.00");
    }

    // ───────── helpers ─────────

    private LedgerEntry buildEntry(UUID walletId, TransactionType type,
                                    String amount, String runningBalance,
                                    LocalDateTime createdAt) {
        return LedgerEntry.builder()
                .id(UUID.randomUUID())
                .transactionId(UUID.randomUUID())
                .walletId(walletId)
                .type(type)
                .amount(new BigDecimal(amount))
                .runningBalance(new BigDecimal(runningBalance))
                .createdAt(createdAt)
                .build();
    }

    private LedgerEntryResponse toResponse(LedgerEntry e) {
        return new LedgerEntryResponse(
                e.getId(), e.getTransactionId(), e.getWalletId(),
                e.getType(), e.getAmount(), e.getRunningBalance(), e.getCreatedAt());
    }
}
