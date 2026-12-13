package com.rewardstream;

import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class History {
    private final Stores stores;
    History(Stores stores) { this.stores = stores; }

    static String order(int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 100 || !Set.of("asc","desc").contains(sort))
            throw new Problem(400,"Invalid page, size or sort");
        return " order by created_at " + sort + ", id " + sort + " limit " + size + " offset " + (long)page * size;
    }

    @GetMapping("/transactions")
    List<Map<String,Object>> transactions(@AuthenticationPrincipal Jwt jwt, @RequestParam(required=false) String status,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="desc") String sort) {
        return stores.tx().queryForList("""
                select t.id,m.name merchant,t.amount,t.currency,t.category,t.status,t.created_at
                from transactions t join merchants m on m.id=t.merchant_id
                where t.customer_id=? and t.status=coalesce(?,t.status)
                """ + order(page,size,sort), jwt.getClaimAsString("customer"),status);
    }

    @GetMapping("/transactions/{id}")
    Map<String,Object> transaction(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id) {
        return stores.tx().queryForList("""
                select id,amount,currency,category,status,occurred_at from transactions where id=? and customer_id=?
                """,id,jwt.getClaimAsString("customer")).stream().findFirst()
                .orElseThrow(() -> new Problem(404,"Transaction not found"));
    }

    @GetMapping("/rewards")
    Map<String,Long> balance(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("points",balance(stores.rw(),jwt.getClaimAsString("customer")));
    }

    static long balance(Store db,String customer) {
        return db.queryForObject("select coalesce(sum(points),0) from reward_ledger where customer_id=?", Long.class, customer);
    }

    @GetMapping("/rewards/ledger")
    List<Map<String,Object>> ledger(@AuthenticationPrincipal Jwt jwt,@RequestParam(required=false) String type,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="desc") String sort) {
        return stores.rw().queryForList("""
                select id,entry_type,points,transaction_id,redemption_id,created_at from reward_ledger
                where customer_id=? and entry_type=coalesce(?,entry_type)
                """ + order(page,size,sort),jwt.getClaimAsString("customer"),type);
    }

    @GetMapping("/redemptions")
    List<Map<String,Object>> redemptions(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="desc") String sort) {
        return stores.rw().queryForList("select id,points,created_at from redemptions where customer_id=?" +
                order(page,size,sort),jwt.getClaimAsString("customer"));
    }
}
