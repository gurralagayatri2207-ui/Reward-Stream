package com.rewardstream;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@SpringBootTest(properties="worker.enabled=false")
@AutoConfigureMockMvc(print = org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint.NONE)
@Testcontainers
class ApiTest {
    static final String password = UUID.randomUUID().toString();
    @Container static PostgreSQLContainer<?> tx = postgres();
    @Container static PostgreSQLContainer<?> rw = postgres();

    static PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>("postgres:16").withPassword(password);
    }

    @DynamicPropertySource
    static void config(DynamicPropertyRegistry r) {
        r.add("db.tx",tx::getJdbcUrl);
        r.add("db.rw",rw::getJdbcUrl);
        r.add("db.user",tx::getUsername);
        r.add("db.password",() -> password);
        r.add("admin.password",() -> password);
        r.add("jwt.secret",() -> UUID.randomUUID().toString());
    }

    @Autowired MockMvc mvc;
    @Autowired Delivery delivery;
    @Autowired Stores stores;
    @Autowired ObjectMapper mapper;
    @Autowired Security security;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void missingEarnMustNotBeAcknowledged(boolean existingReceipt) throws Exception {
        var source = stores.tx();
        var rewards = stores.rw();
        String name = "member" + UUID.randomUUID();
        register(name);
        String customer = source.queryForObject("select customer_id from accounts where username=?",String.class,name);
        var admin = "Bearer " + mapper.readTree(submit("login",null,null,
                Map.of("username","admin","password",password),200)).get("token").asText();
        String receipt = submit("admin/transactions",admin,name,Map.of("customerId",customer,"amount","100.00",
                "merchant","Market","category","GROCERY","externalTransactionId",name),200);
        String id = mapper.readTree(receipt).get("id").asText();
        UUID event = source.queryForObject("select id from outbox_events where aggregate_id=?",UUID.class,id);
        var time = source.queryForObject("select occurred_at from transactions where id=?",
                java.time.OffsetDateTime.class,UUID.fromString(id));
        // A legacy projection alone cannot establish whether the 200-point earn was posted.
        rewards.update("""
                insert into transaction_projections(transaction_id,customer_id,amount,category,occurred_at,status)
                values (?,?,100.00,'GROCERY',?,'PROCESSED')
                """,id,customer,time);
        if (existingReceipt)
            rewards.update("insert into processed_events(event_id,event_type) values (?,'PURCHASE')",event);
        assertTrue(delivery.next());
        assertAll(
                () -> assertEquals("DEAD",source.queryForObject(
                        "select status from outbox_events where id=?",String.class,event)),
                () -> assertEquals("FAILED",source.queryForObject(
                        "select status from transactions where id=?",String.class,UUID.fromString(id))),
                () -> assertEquals(0,History.balance(rewards,customer)),
                () -> assertEquals(existingReceipt ? 1 : 0,rewards.queryForObject(
                        "select count(*) from processed_events where event_id=?",Integer.class,event)));
    }

    @Test
    void foreign_key_requires_known_customer() {
        var db = stores.tx();
        var merchant = UUID.randomUUID().toString();
        db.update("insert into merchants(id,name) values (?,?)",merchant,"Fixture");
        var failure = assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> db.update("""
                        insert into transactions(id,external_transaction_id,customer_id,merchant_id,amount,category,occurred_at,status)
                        values (gen_random_uuid(),?,?,?,1.00,'OTHER',now(),'ACCEPTED')
                        """,UUID.randomUUID().toString(),UUID.randomUUID().toString(),merchant));
        var cause = assertInstanceOf(org.postgresql.util.PSQLException.class,failure.getMostSpecificCause());
        assertEquals("23503",cause.getSQLState());
        assertEquals("transactions_customer_id_fkey",cause.getServerErrorMessage().getConstraint());
    }

    @Test
    void redemptionLedgerRequiresMatchingOwner() {
        var db = stores.rw();
        var redemption = UUID.randomUUID();
        db.update("insert into redemptions(id,customer_id,points,idempotency_key) values (?,?,1,?)",
                redemption,UUID.randomUUID().toString(),"fixture");
        var failure = assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> db.update("insert into reward_ledger(customer_id,entry_type,points,redemption_id) values (?,'REDEEM',-1,?)",
                        UUID.randomUUID().toString(),redemption));
        var cause = assertInstanceOf(org.postgresql.util.PSQLException.class,failure.getMostSpecificCause());
        assertEquals("23503",cause.getSQLState());
        assertEquals("reward_ledger_redemption_id_customer_id_fkey",cause.getServerErrorMessage().getConstraint());
    }

    @Test
    void staleEventCannotCreditRefundedPurchase() {
        var db = stores.tx();
        String customer = UUID.randomUUID().toString();
        UUID id = UUID.randomUUID();
        db.update("insert into customers(id,display_name) values (?,?)",customer,"Fixture");
        db.update("insert into merchants(id,name) values (?,?)",customer,"Fixture");
        db.update("""
                insert into transactions(id,external_transaction_id,customer_id,merchant_id,amount,category,occurred_at,status)
                values (?,?,?,?,10,'OTHER',now(),'REFUNDED')
                """,id,id.toString(),customer,customer);
        db.update("insert into outbox_events(id,aggregate_id,event_type,payload) values (?,?,'PURCHASE','{}')",
                id,id.toString());
        try {
            assertTrue(delivery.next());
            assertEquals(0,History.balance(stores.rw(),customer));
            assertNotEquals("PUBLISHED",db.queryForObject("select status from outbox_events where id=?",String.class,id));
        } finally {
            db.update("delete from outbox_events where id=?",id);
        }
    }

    @Test
    void rejectsSignedAdminTokenWithoutExpiry() throws Exception {
        var claims = org.springframework.security.oauth2.jwt.JwtClaimsSet.builder()
                .issuer(Security.ISSUER).subject(UUID.randomUUID().toString()).claim("scope","ADMIN").build();
        var header = org.springframework.security.oauth2.jwt.JwsHeader.with(
                org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256).build();
        var token = security.encoder.encode(org.springframework.security.oauth2.jwt.JwtEncoderParameters
                .from(header,claims)).getTokenValue();
        mvc.perform(get("/api/admin/customers").header("Authorization","Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidProfileTextIsClientError() throws Exception {
        submit("register",null,null,Map.of("username","badname","password",password,"displayName","abc\0xyz"),400);
    }

    @Test
    void roleAndInputBoundaries() throws Exception {
        var member = register("member");
        var admin = "Bearer " + mapper.readTree(submit("login",null,null,
                Map.of("username","admin","password",password),200)).get("token").asText();
        submit("admin/transactions",member,"blocked",Map.of(),403);
        submit("redemptions",admin,"blocked",Map.of("points",1),403);
        submit("redemptions",member,null,Map.of("points",1),400);
        submit("redemptions",member,"bad",Map.of("points",1.5),400);
        submit("register",null,null,Map.of("username","extra","password",password,"displayName","extra","role","ADMIN"),400);
        mvc.perform(get("/api/transactions?size=101").header("Authorization",member))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").exists());
    }

    String submit(String path,String token,String key,Object body,int status) throws Exception {
        var request = post("/api/"+path).contentType("application/json").content(mapper.writeValueAsBytes(body));
        if (token != null) request.header("Authorization",token);
        if (key != null) request.header("Idempotency-Key",key);
        return mvc.perform(request).andExpect(status().is(status)).andReturn().getResponse().getContentAsString();
    }

    String register(String name) throws Exception {
        return "Bearer " + mapper.readTree(submit("register",null,null,
                Map.of("username",name,"password",password,"displayName",name),200)).get("token").asText();
    }

    @Test
    void accessAndRollback() throws Exception {
        mvc.perform(get("/api/account")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/account").header("Authorization","Bearer invalid")).andExpect(status().isUnauthorized());
        var token = register("alice");
        mvc.perform(get("/api/admin/customers").header("Authorization",token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/account").header("Authorization",token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.password_hash").doesNotExist());
        var db = stores.tx();
        var count = db.queryForObject("select count(*) from customers",Long.class);
        submit("register",null,null,Map.of("username","alice","displayName","alice","password",password),409);
        assertEquals(count,db.queryForObject("select count(*) from customers",Long.class));
        submit("redemptions",token,"key",Map.of("points",-1),400);
        submit("login",null,null,Map.of("username","alice","password",UUID.randomUUID()),401);
    }

    @Test
    void creditReplayAndConcurrentSpending() throws Exception {
        var token = register("buyer");
        var customer = stores.tx().queryForObject("select customer_id from accounts where username='buyer'",String.class);
        var admin = "Bearer " + mapper.readTree(submit("login",null,null,
                Map.of("username","admin","password",password),200)).get("token").asText();
        var body = new HashMap<String,Object>(Map.of("customerId",customer,"amount","10.25","merchant","Market",
                "category","GROCERY","externalTransactionId","sale"));
        var path = "admin/transactions";
        var receipt = submit(path,admin,"one",body,200);
        assertEquals(receipt,submit(path,admin,"one",body,200));
        submit(path,admin,"two",body,409);
        body.put("amount","12");
        submit(path,admin,"one",body,409);
        String id = mapper.readTree(receipt).get("id").asText();
        mvc.perform(get("/api/transactions/"+id).header("Authorization",register("other"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/transactions?size=1&status=PENDING_REWARDS").header("Authorization",token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        assertTrue(delivery.next());
        // Simulate the source rollback after the rewards commit, including purchase status.
        stores.tx().update("update transactions set status='PENDING_REWARDS' where id=?",UUID.fromString(id));
        stores.tx().update("update outbox_events set status='PENDING' where aggregate_id=?",id);
        assertTrue(delivery.next());
        assertEquals("REWARDS_CREDITED",stores.tx().queryForObject(
                "select status from transactions where id=?",String.class,UUID.fromString(id)));
        stores.tx().update("update outbox_events set status='PENDING' where aggregate_id=?",id);
        assertTrue(delivery.next());
        assertFalse(delivery.next());
        mvc.perform(get("/api/rewards").header("Authorization",token)).andExpect(jsonPath("$.points").value(20));

        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Integer> spend = () -> {
                gate.await(5,TimeUnit.SECONDS);
                return mvc.perform(post("/api/redemptions").header("Authorization",token)
                        .header("Idempotency-Key",UUID.randomUUID()).contentType("application/json")
                        .content("{\"points\":15}")).andReturn().getResponse().getStatus();
            };
            var first = pool.submit(spend);
            var second = pool.submit(spend);
            assertEquals(Set.of(200,409),Set.of(first.get(),second.get()));
        }
        String debit = submit("redemptions",token,"final",Map.of("points",5),200);
        assertEquals(debit,submit("redemptions",token,"final",Map.of("points",5),200));
        submit("redemptions",token,"final",Map.of("points",1),409);
        assertEquals(0,History.balance(stores.rw(),customer));
        assertThrows(org.springframework.dao.DataAccessException.class,
                () -> stores.rw().update("delete from reward_ledger where customer_id=?",customer));
    }

    @Test
    void missingRuleRollsBackConsumerAndZeroPointsCanFinish() throws Exception {
        register("small");
        var db = stores.tx();
        var rewards = stores.rw();
        String customer = db.queryForObject("select customer_id from accounts where username='small'",String.class);
        var admin = "Bearer " + mapper.readTree(submit("login",null,null,
                Map.of("username","admin","password",password),200)).get("token").asText();
        var result = submit("admin/transactions",admin,"tiny",Map.of("customerId",customer,"amount","0.01",
                "merchant","Shop","category","OTHER","externalTransactionId","tiny"),200);
        String id = mapper.readTree(result).get("id").asText();
        UUID event = db.queryForObject("select id from outbox_events where aggregate_id=?",UUID.class,id);
        rewards.update("update reward_rules set effective_to='2001-01-01' where category='OTHER'");
        try {
            assertTrue(delivery.next());
            assertEquals(0,rewards.queryForObject("select count(*) from processed_events where event_id=?",Integer.class,event));
            assertEquals(0,rewards.queryForObject("select count(*) from transaction_projections where transaction_id=?",Integer.class,id));
        } finally {
            rewards.update("update reward_rules set effective_to=null where category='OTHER'");
        }
        db.update("update outbox_events set available_at=now() where id=?",event);
        assertTrue(delivery.next());
        assertEquals("PUBLISHED",db.queryForObject("select status from outbox_events where id=?",String.class,event));
        assertEquals(0,History.balance(rewards,customer));
        assertEquals("ZERO_POINTS",rewards.queryForObject(
                "select status from transaction_projections where transaction_id=?",String.class,id));
        db.update("update transactions set status='PENDING_REWARDS' where id=?",UUID.fromString(id));
        db.update("update outbox_events set status='PENDING',available_at=now() where id=?",event);
        assertTrue(delivery.next());
        assertEquals("PUBLISHED",db.queryForObject("select status from outbox_events where id=?",String.class,event));
        assertEquals(0,rewards.queryForObject(
                "select count(*) from reward_ledger where transaction_id=?",Integer.class,id));
    }

    @Test
    void poisonEventStopsAfterFiveFailures() {
        var db = stores.tx();
        UUID event = UUID.randomUUID();
        db.update("insert into outbox_events(id,aggregate_id,event_type,payload) values (?,'x','UNKNOWN','{}')",event);
        for (int i=1;i<=5;i++) {
            db.update("update outbox_events set available_at=now() where id=?",event);
            assertTrue(delivery.next());
            assertEquals(i,db.queryForObject("select attempts from outbox_events where id=?",Integer.class,event));
        }
        assertEquals("DEAD",db.queryForObject("select status from outbox_events where id=?",String.class,event));
    }
}
