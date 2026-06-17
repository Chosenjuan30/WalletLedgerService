package com.digicore.walletledger.repository;

import com.digicore.walletledger.domain.LedgerEntry;
import com.digicore.walletledger.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    List<LedgerEntry> findByWalletIdOrderByCreatedAtAsc(UUID walletId);

    @Query("SELECT COALESCE(SUM(e.amount), 0.0) FROM LedgerEntry e WHERE e.walletId = :walletId AND e.type = :type")
    BigDecimal sumAmountByWalletIdAndType(@Param("walletId") UUID walletId, @Param("type") TransactionType type);
}
