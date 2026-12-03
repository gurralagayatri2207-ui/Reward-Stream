package com.rewardstream.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Boots the full application against real PostgreSQL: Flyway migrates and Hibernate (ddl-auto=validate)
 * confirms every entity matches the migrated schema.
 */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
class TransactionApplicationIT {

    @Autowired Flyway flyway;

    @Test
    void context_starts_and_migrations_are_current() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("1");
    }
}
