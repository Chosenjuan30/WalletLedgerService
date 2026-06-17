package com.digicore.walletledger.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI walletLedgerOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Wallet Ledger Service API")
                        .description("""
                                A double-entry wallet ledger service.

                                **Key design decisions:**
                                - **Balance derivation**: The wallet balance is never stored. It is always computed
                                  as SUM(CREDIT ledger entries) − SUM(DEBIT ledger entries) for completed transactions.
                                - **Idempotency**: Every transaction request must carry a unique `idempotencyKey`.
                                  Submitting the same key twice returns the original transaction without side effects.
                                  Enforced via a DB unique constraint; a `DataIntegrityViolationException` is caught
                                  and resolved by returning the existing record.
                                - **Transaction lifecycle**: PENDING → COMPLETED (creates a ledger entry) or
                                  PENDING → FAILED (no ledger entry; `failureReason` is populated). Transitions are
                                  one-way — no reversals.
                                - **Ledger immutability**: LedgerEntry rows are insert-only. They are never updated
                                  or deleted.
                                - **Atomicity**: The POST /transfers endpoint debits the source and credits the
                                  destination inside a single `@Transactional` method.
                                """)
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Digicore Engineering")
                                .email("engineering@digicore.com"))
                        .license(new License()
                                .name("MIT")
                                .url("https://opensource.org/licenses/MIT")));
    }
}
