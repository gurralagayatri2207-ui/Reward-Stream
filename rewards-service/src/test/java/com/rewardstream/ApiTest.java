package com.rewardstream;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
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
@AutoConfigureMockMvc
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
