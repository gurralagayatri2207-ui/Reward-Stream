package com.rewardstream.transaction.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rewardstream.transaction.PostgresTestcontainersConfig;
import com.rewardstream.transaction.domain.TransactionStatus;
import com.rewardstream.transaction.entity.CustomerEntity;
import com.rewardstream.transaction.entity.MerchantEntity;
import com.rewardstream.transaction.entity.TransactionEntity;
import com.rewardstream.transaction.entity.TransactionIdempotencyEntity;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;

/** Runs the real Flyway migrations against PostgreSQL in Docker, then exercises the repositories. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestcontainersConfig.class)
class TransactionPersistenceIT {

    @Autowired TransactionRepository transactions;
    @Autowired TransactionIdempotencyRepository idempotency;
    @Autowired CustomerRepository customers;
    @Autowired MerchantRepository merchants;
    @Autowired EntityManager em;

    @BeforeEach
    void seed() {
        customers.save(new CustomerEntity("cus_1", "Demo Customer"));
        merchants.save(new MerchantEntity("mer_1", "Acme Market"));
    }

    private TransactionEntity txn(String externalId, String amount, Instant at) {
        return new TransactionEntity(UUID.randomUUID(), externalId, "cus_1", "mer_1",
                new BigDecimal(amount), "GROCERY", at);
    }

    @Test
    void flyway_migration_v1_applied() {
        Object version = em.createNativeQuery(
                "select version from flyway_schema_history where success order by installed_rank desc limit 1")
                .getSingleResult();
        assertThat(version).isEqualTo("1");
    }

    @Test
    void saves_and_reloads_exact_money_and_status() {
        var saved = transactions.saveAndFlush(txn("ext-1", "125.50", Instant.parse("2026-01-05T10:00:00Z")));
        em.clear();
        var loaded = transactions.findByExternalTransactionId("ext-1").orElseThrow();
        assertThat(loaded.getId()).isEqualTo(saved.getId());
        assertThat(loaded.getAmount()).isEqualTo(new BigDecimal("125.50"));
        assertThat(loaded.getCurrency()).isEqualTo("USD");
        assertThat(loaded.getStatus()).isEqualTo(TransactionStatus.ACCEPTED);
        assertThat(loaded.getCreatedAt()).isNotNull();
    }

    @Test
    void customer_history_is_paged_newest_first() {
        transactions.save(txn("a", "1.00", Instant.parse("2026-01-01T00:00:00Z")));
        transactions.save(txn("b", "2.00", Instant.parse("2026-01-03T00:00:00Z")));
        transactions.save(txn("c", "3.00", Instant.parse("2026-01-02T00:00:00Z")));
        transactions.flush();
        var page = transactions.findByCustomerIdOrderByOccurredAtDesc("cus_1", PageRequest.of(0, 2));
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(TransactionEntity::getExternalTransactionId)
                .isEqualTo(List.of("b", "c"));
    }

    @Test
    void status_update_bumps_optimistic_lock_version() {
        var t = transactions.saveAndFlush(txn("ext-v", "5.00", Instant.now()));
        long v0 = t.getVersion();
        t.transitionTo(TransactionStatus.PENDING_REWARDS);
        transactions.saveAndFlush(t);
        assertThat(t.getVersion()).isEqualTo(v0 + 1);
        assertThat(transactions.countByStatus(TransactionStatus.PENDING_REWARDS)).isEqualTo(1);
    }

    @Test
    void duplicate_external_transaction_id_is_rejected_by_database() {
        transactions.saveAndFlush(txn("dup", "10.00", Instant.now()));
        assertThatThrownBy(() -> transactions.saveAndFlush(txn("dup", "10.00", Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining("uq_transactions_external_id");
    }

    @Test
    void idempotency_key_is_unique_and_fingerprint_is_checked() {
        var t = transactions.saveAndFlush(txn("ext-i", "10.00", Instant.now()));
        String fp = "a".repeat(64);
        idempotency.saveAndFlush(new TransactionIdempotencyEntity("key-1", fp, t.getId()));
        em.clear();
        var stored = idempotency.findById("key-1").orElseThrow();
        assertThat(stored.matches(fp)).isTrue();
        assertThat(stored.matches("b".repeat(64))).isFalse();
        // A second row with the same key must fail in the database (not just in Java).
        assertThatThrownBy(() -> em.createNativeQuery(
                "insert into transaction_idempotency (idempotency_key, payload_fingerprint, transaction_id) "
                        + "values ('key-1', :fp, :tx)")
                .setParameter("fp", "b".repeat(64)).setParameter("tx", t.getId()).executeUpdate())
                .hasStackTraceContaining("transaction_idempotency_pkey");
    }

    @Test
    void database_rejects_unknown_status() {
        var t = transactions.saveAndFlush(txn("ext-c", "10.00", Instant.now()));
        assertThatThrownBy(() -> em.createNativeQuery(
                "update transactions set status = 'BOGUS' where id = :id").setParameter("id", t.getId())
                .executeUpdate())
                .hasStackTraceContaining("transactions_status_check");
    }

    @Test
    void database_rejects_zero_amount() {
        assertThatThrownBy(() -> em.createNativeQuery(
                "insert into transactions (id, external_transaction_id, customer_id, merchant_id, amount, category, "
                        + "occurred_at, status) values (gen_random_uuid(), 'z', 'cus_1', 'mer_1', 0, 'OTHER', now(), "
                        + "'ACCEPTED')").executeUpdate())
                .hasStackTraceContaining("transactions_amount_check");
    }

    @Test
    void foreign_key_requires_known_customer() {
        var orphan = new TransactionEntity(UUID.randomUUID(), "orphan", "cus_missing", "mer_1",
                new BigDecimal("1.00"), "OTHER", Instant.now());
        assertThatThrownBy(() -> transactions.saveAndFlush(orphan))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
