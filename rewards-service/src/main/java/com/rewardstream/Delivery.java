package com.rewardstream;

import com.rewardstream.rewards.rules.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class Delivery {
    private final Store tx;
    private final Store rw;
    Delivery(Stores stores) {
        tx = stores.tx();
        rw = stores.rw();
    }

    record Event(UUID id, String aggregate, String type, int attempts) {}
    record Purchase(String customer, BigDecimal amount, RewardCategory category, OffsetDateTime time, String status) {}

    boolean next() {
        return tx.atomic.execute(s -> {
            var due = tx.query("""
                    select id,aggregate_id,event_type,attempts from outbox_events
                    where status='PENDING' and available_at<=now()
                    order by available_at,created_at limit 1 for update skip locked
                    """,(r,n) -> new Event(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getInt(4)));
            if (due.isEmpty()) return false;
            var event = due.getFirst();
            // Roll back source-side SQL errors before recording a failed attempt.
            Object savepoint = s.createSavepoint();
            try {
                if (!"PURCHASE".equals(event.type())) throw new IllegalStateException();
                var purchase = tx.queryForObject("""
                        select customer_id,amount,category,occurred_at,status from transactions where id=? for update
                        """,(r,n) -> new Purchase(r.getString(1),r.getBigDecimal(2),
                        RewardCategory.valueOf(r.getString(3)),r.getObject(4,OffsetDateTime.class),r.getString(5)),
                        UUID.fromString(event.aggregate()));
                if (!"PENDING_REWARDS".equals(purchase.status()) && !"REWARDS_CREDITED".equals(purchase.status()))
                    throw new IllegalStateException("Purchase is not eligible for credit");
                // Even an already-credited source must pass the same durable outcome check.
                rw.atomic.executeWithoutResult(t -> credit(event,purchase));
                tx.update("update outbox_events set status='PUBLISHED',published_at=now() where id=?",event.id());
                tx.update("""
                        update transactions set status='REWARDS_CREDITED',version=version+1,updated_at=now()
                        where id=? and status='PENDING_REWARDS'
                        """,UUID.fromString(event.aggregate()));
            } catch (RuntimeException failure) {
                s.rollbackToSavepoint(savepoint);
                // A retry cannot establish a missing historical entitlement. Leave the
                // evidence intact and send it directly to the existing reconciliation queue.
                boolean dead = failure instanceof ReconciliationRequired || event.attempts() >= 4;
                tx.update("""
                        update outbox_events set attempts=attempts+1,status=?,published_at=null,
                        available_at=now()+power(2,least(attempts,8))*interval '1 second' where id=?
                        """,dead ? "DEAD" : "PENDING",event.id());
                if (dead && "PURCHASE".equals(event.type()))
                    tx.update("""
                            update transactions set status='FAILED',updated_at=now(),version=version+1
                            where id::text=? and status='PENDING_REWARDS'
                            """,event.aggregate());
                LoggerFactory.getLogger(Delivery.class).warn("Event {} attempt {} failed ({})",
                        event.id(),event.attempts()+1,failure.getClass().getSimpleName());
            }
            return true;
        });
    }

    private static final class ReconciliationRequired extends RuntimeException {}

    private void credit(Event event, Purchase p) {
        rw.serialize(p.customer());
        boolean newEvent = rw.update("""
                insert into processed_events(event_id,event_type) values (?,?) on conflict (event_id) do nothing
                """,event.id(),event.type()) == 1;
        if (!newEvent && !event.type().equals(rw.queryForObject(
                "select event_type from processed_events where event_id=?",String.class,event.id())))
            throw new ReconciliationRequired();

        var result = calculate(p);
        // PROCESSED alone is ambiguous on old rows. Positive outcomes require the
        // immutable earn. Only a fresh zero calculation may write ZERO_POINTS.
        String status = result.points() == 0 ? "ZERO_POINTS" : "PROCESSED";
        if (newEvent && "PENDING_REWARDS".equals(p.status())) {
            boolean newProjection = rw.update("""
                    insert into transaction_projections(transaction_id,customer_id,amount,category,occurred_at,status)
                    values (?,?,?,?,?,?) on conflict (transaction_id) do nothing
                    """,event.aggregate(),p.customer(),p.amount(),p.category().name(),p.time(),status) == 1;
            if (newProjection && result.points() > 0)
                rw.update("""
                        insert into reward_ledger(customer_id,entry_type,points,transaction_id,rule_id)
                        values (?,'EARN',?,?,?)
                        """,p.customer(),result.points(),event.aggregate(),result.rule().id());
        }
        verifyOutcome(event.aggregate(),p,status,result);
    }

    private void verifyOutcome(String id, Purchase p, String status, RewardCalculator.Result result) {
        // Recalculation can veto an inconsistent replay, never authorize a historical
        // top-up. Throwing rolls back any new receipt before the source handles failure.
        var verified = rw.queryForList("""
                select p.transaction_id from transaction_projections p
                left join reward_ledger e on e.transaction_id=p.transaction_id and e.entry_type='EARN'
                where p.transaction_id=? and p.customer_id=? and p.amount=? and p.category=?
                  and p.occurred_at=? and p.status=?
                  and ((? = 0 and e.id is null)
                       or (e.customer_id=p.customer_id and e.points=? and e.rule_id=?))
                  and not exists (select 1 from reward_ledger r
                                  where r.transaction_id=p.transaction_id and r.entry_type='REFUND_REVERSAL')
                for update of p
                """,String.class,id,p.customer(),p.amount(),p.category().name(),p.time(),status,
                result.points(),result.points(),result.rule().id());
        if (verified.size() != 1) throw new ReconciliationRequired();
    }

    private RewardCalculator.Result calculate(Purchase p) {
        var rules = rw.query("""
                select id,category,points_per_usd,effective_from,effective_to from reward_rules
                where category in (?,'OTHER') and effective_from<=? and (effective_to is null or effective_to>?)
                """,(r,n) -> new RewardRule(r.getLong(1),RewardCategory.valueOf(r.getString(2)),
                r.getBigDecimal(3),r.getTimestamp(4).toInstant(),
                r.getTimestamp(5)==null ? null : r.getTimestamp(5).toInstant()),p.category().name(),p.time(),p.time());
        return RewardCalculator.calculate(p.amount(),p.category(),p.time().toInstant(),rules);
    }
}

@Component
@ConditionalOnProperty(name="worker.enabled",matchIfMissing=true)
class Poller {
    private final Delivery delivery;
    Poller(Delivery delivery) { this.delivery = delivery; }

    @Scheduled(fixedDelayString="${worker.delay:1000}")
    void poll() {
        for (int i=0; i<50; i++) {
            if (!delivery.next()) break;
        }
    }
}
