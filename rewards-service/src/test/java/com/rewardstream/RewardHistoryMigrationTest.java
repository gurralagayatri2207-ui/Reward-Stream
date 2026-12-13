package com.rewardstream;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class RewardHistoryMigrationTest {
    private static final String PASSWORD = UUID.randomUUID().toString();
    @Container static PostgreSQLContainer<?> tx = new PostgreSQLContainer<>("postgres:16").withPassword(PASSWORD);
    @Container static PostgreSQLContainer<?> rw = new PostgreSQLContainer<>("postgres:16").withPassword(PASSWORD);

    private JdbcTemplate versionOne(PostgreSQLContainer<?> db, String location) {
        var data = new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), PASSWORD);
        Flyway.configure().dataSource(data).locations(location).target("1").load().migrate();
        return new JdbcTemplate(data);
    }

    private record Purchase(UUID id, UUID event) {}

    private Purchase seed(JdbcTemplate source, JdbcTemplate rewards, String status,
                          String amount, boolean projection, boolean receipt, Integer earn) {
        var purchase = new Purchase(UUID.randomUUID(), UUID.randomUUID());
        String id = purchase.id().toString();
        source.update("""
                insert into transactions(id,external_transaction_id,customer_id,merchant_id,amount,category,occurred_at,status)
                values (?,?,'legacy','market',?,'GROCERY','2025-01-01T00:00:00Z',?)
                """,purchase.id(),id,new BigDecimal(amount),status);
        source.update("insert into outbox_events(id,aggregate_id,event_type,payload) values (?,?,'PURCHASE','{}')",
                purchase.event(),id);
        if (projection)
            rewards.update("""
                    insert into transaction_projections(transaction_id,customer_id,amount,category,occurred_at,status)
                    values (?,'legacy',?,'GROCERY','2025-01-01T00:00:00Z','PROCESSED')
                    """,id,new BigDecimal(amount));
        if (receipt)
            rewards.update("insert into processed_events(event_id,event_type) values (?,'PURCHASE')",purchase.event());
        if (earn != null)
            rewards.update("""
                    insert into reward_ledger(customer_id,entry_type,transaction_id,points,rule_id)
                    select 'legacy','EARN',?,?,id from reward_rules where category='GROCERY'
                    """,id,earn);
        return purchase;
    }

    @Test
    void populatedUpgradeVerifiesHistoryWithoutBackfillingCredits() {
        var app = new RewardStream();
        app.user = tx.getUsername();
        app.password = PASSWORD;
        var source = versionOne(tx,"classpath:transactions/db/migration");
        var rewards = versionOne(rw,"classpath:db/migration");
        source.update("insert into customers(id,display_name) values ('legacy','Legacy')");
        source.update("insert into merchants(id,name) values ('market','Market')");

        var complete = seed(source,rewards,"PENDING_REWARDS","100",true,true,200);
        var ambiguousZero = seed(source,rewards,"PENDING_REWARDS","0.01",true,true,null);
        var missing = seed(source,rewards,"PENDING_REWARDS","100",true,false,null);
        var receiptOnly = seed(source,rewards,"PENDING_REWARDS","100",false,true,null);
        var acknowledged = seed(source,rewards,"REWARDS_CREDITED","100",true,true,null);
        var wrongPoints = seed(source,rewards,"PENDING_REWARDS","100",true,true,199);
        var wrongAmount = seed(source,rewards,"PENDING_REWARDS","100",true,false,200);
        rewards.update("update transaction_projections set amount=99 where transaction_id=?",wrongAmount.id().toString());
        var ledger = rewards.queryForList("select * from reward_ledger order by id");
        var projections = rewards.queryForList("select * from transaction_projections order by transaction_id");
        var receipts = rewards.queryForList("select * from processed_events order by event_id");

        // Upgrade both populated V1 databases using the same Flyway configuration as startup.
        try (var purchases = app.purchases(tx.getJdbcUrl()); var points = app.rewards(rw.getJdbcUrl())) {
            var delivery = new Delivery(app.stores(purchases,points));
            for (var db : new JdbcTemplate[]{source,rewards})
                assertEquals(2,db.queryForObject("""
                        select count(*) from flyway_schema_history where version in ('1','2') and success
                        """,Integer.class));
            var ambiguous = List.of(ambiguousZero,missing,receiptOnly,acknowledged,wrongPoints,wrongAmount);
            for (int i=0; i<1+ambiguous.size(); i++) assertTrue(delivery.next());
            assertFalse(delivery.next());
            assertEquals("PUBLISHED",eventStatus(source,complete.event()));
            for (var item : ambiguous)
                assertEquals("DEAD",eventStatus(source,item.event()),item.toString());
            assertEquals(receipts,rewards.queryForList("select * from processed_events order by event_id"));

            // A fresh event ID for an existing purchase must still verify the original effect.
            assertEquals("PUBLISHED",redeliver(source,delivery,complete));
            assertEquals("DEAD",redeliver(source,delivery,missing));
            assertEquals(ledger,rewards.queryForList("select * from reward_ledger order by id"));
            assertEquals(projections,rewards.queryForList("select * from transaction_projections order by transaction_id"));
        }
    }

    private String redeliver(JdbcTemplate source, Delivery delivery, Purchase purchase) {
        UUID event = UUID.randomUUID();
        source.update("update transactions set status='PENDING_REWARDS' where id=?",purchase.id());
        source.update("insert into outbox_events(id,aggregate_id,event_type,payload) values (?,?,'PURCHASE','{}')",
                event,purchase.id().toString());
        assertTrue(delivery.next());
        return eventStatus(source,event);
    }

    private String eventStatus(JdbcTemplate source, UUID event) {
        return source.queryForObject("select status from outbox_events where id=?",String.class,event);
    }
}
