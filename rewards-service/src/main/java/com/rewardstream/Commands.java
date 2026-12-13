package com.rewardstream;

import com.rewardstream.rewards.rules.RewardCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Commands {
    private final Stores stores;
    Commands(Stores stores) { this.stores = stores; }

    record Purchase(@NotNull UUID customerId,
                    @NotBlank @Size(max=100) @Pattern(regexp="[^\\x00]*") String externalTransactionId,
                    @NotBlank @Size(max=200) @Pattern(regexp="[^\\x00]*") String merchant,
                    @NotNull RewardCategory category,
                    @NotNull @Positive @Digits(integer=12,fraction=2) BigDecimal amount) {}
    record Debit(@Positive long points) {}
    record Receipt(UUID id) {}

    private static String hash(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static void checkKey(String key) {
        if (!key.matches("[A-Za-z0-9_.:-]{1,100}")) throw new Problem(400,"Invalid Idempotency-Key");
    }

    @PostMapping("/admin/transactions")
    Receipt purchase(@RequestHeader("Idempotency-Key") String key, @Valid @RequestBody Purchase p) {
        checkKey(key);
        Store db = stores.tx();
        String merchant = hash(p.merchant());
        String customer = p.customerId().toString();
        String fingerprint = hash(customer + "|" + merchant + "|" + p.category() + "|" +
                p.amount().setScale(2).toPlainString() + "|" + p.externalTransactionId());
        return db.atomic.execute(s -> {
            db.serialize(key);
            var previous = db.queryForList("""
                    select transaction_id,payload_fingerprint from transaction_idempotency where idempotency_key=?
                    """,key);
            if (!previous.isEmpty()) {
                var row = previous.getFirst();
                if (!fingerprint.equals(row.get("payload_fingerprint"))) throw new Problem(409,"Key already used");
                return new Receipt((UUID)row.get("transaction_id"));
            }
            if (db.queryForList("select id from customers where id=?",customer).isEmpty())
                throw new Problem(404,"Unknown customer");
            UUID id = UUID.randomUUID();
            db.update("insert into merchants(id,name) values (?,?) on conflict do nothing", merchant,p.merchant());
            db.update("""
                    insert into transactions(id,external_transaction_id,customer_id,merchant_id,amount,category,occurred_at,status)
                    values (?,?,?,?,?,?,now(),'PENDING_REWARDS')
                    """,id,p.externalTransactionId(),customer,merchant,p.amount(),p.category().name());
            db.update("insert into transaction_idempotency(idempotency_key,payload_fingerprint,transaction_id) values (?,?,?)",
                    key,fingerprint,id);
            db.update("""
                    insert into outbox_events(id,aggregate_id,event_type,payload)
                    values (?,?,'PURCHASE',jsonb_build_object('transactionId',?::text))
                    """,UUID.randomUUID(),id.toString(),id);
            return new Receipt(id);
        });
    }

    @PostMapping("/redemptions")
    Receipt redeem(@AuthenticationPrincipal Jwt jwt,@RequestHeader("Idempotency-Key") String key,
                   @Valid @RequestBody Debit debit) {
        checkKey(key);
        String customer = jwt.getClaimAsString("customer");
        Store db = stores.rw();
        return db.atomic.execute(s -> {
            // READ COMMITTED takes a fresh snapshot for the balance after waiting for the lock.
            db.serialize(customer);
            var previous = db.queryForList("select id,points from redemptions where customer_id=? and idempotency_key=?",
                    customer,key);
            if (!previous.isEmpty()) {
                var row = previous.getFirst();
                if (!Long.valueOf(debit.points()).equals(row.get("points"))) throw new Problem(409,"Key already used");
                return new Receipt((UUID)row.get("id"));
            }
            if (debit.points() > History.balance(db, customer)) throw new Problem(409,"Insufficient points");
            UUID id = UUID.randomUUID();
            db.update("insert into redemptions(id,customer_id,points,idempotency_key) values (?,?,?,?)",
                    id,customer,debit.points(),key);
            db.update("insert into reward_ledger(customer_id,entry_type,points,redemption_id) values (?,'REDEEM',?,?)",
                    customer,-debit.points(),id);
            return new Receipt(id);
        });
    }
}
