package com.rewardstream;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class Accounts {
    private final Store db;
    private final Security security;
    private final String dummy;
    static final String USER = "[a-z][a-z0-9_.-]{2,63}";

    Accounts(Stores stores, Security security, @Value("${admin.password}") String admin) {
        this.db = stores.tx();
        this.security = security;
        dummy = security.passwords.encode(UUID.randomUUID().toString());
        if (!admin.isEmpty()) {
            if (admin.startsWith("CHANGE_ME")) throw new IllegalArgumentException("Replace admin password");
            validatePassword(admin);
            db.update("""
                    insert into accounts(id,username,password_hash,role) values (?,'admin',?,'ADMIN')
                    on conflict (username) do nothing
                    """, UUID.randomUUID(), security.passwords.encode(admin));
        }
    }

    record Registration(@NotNull @Pattern(regexp=USER) String username,
                        @NotBlank @Size(max=72) String password,
                        @NotBlank @Size(max=120) @Pattern(regexp="[^\\x00]*") String displayName) {}
    record Login(@NotNull @Pattern(regexp=USER) String username, @NotBlank @Size(max=72) String password) {}
    record Profile(@NotBlank @Size(max=120) @Pattern(regexp="[^\\x00]*") String displayName) {}

    private static void validatePassword(String password) {
        if (password.isBlank() || password.length() < 12 ||
                password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new Problem(400, "Password requires 12 characters and at most 72 bytes");
    }

    @PostMapping("/register")
    Map<String, String> register(@Valid @RequestBody Registration input) {
        if ("admin".equals(input.username())) throw new Problem(409, "Reserved username");
        validatePassword(input.password());
        String hash = security.passwords.encode(input.password());
        String customer = UUID.randomUUID().toString();
        UUID id = UUID.randomUUID();
        db.atomic.executeWithoutResult(s -> {
            db.update("insert into customers(id,display_name) values (?,?)", customer, input.displayName());
            db.update("insert into accounts(id,customer_id,username,password_hash,role) values (?,?,?,?,'CUSTOMER')",
                    id, customer, input.username(), hash);
        });
        return Map.of("token", security.issue(id.toString(), "CUSTOMER", customer));
    }

    @PostMapping("/login")
    Map<String,String> login(@Valid @RequestBody Login input) {
        var rows = db.queryForList("select id,role,customer_id,password_hash from accounts where username=?", input.username());
        var row = rows.isEmpty() ? Map.<String,Object>of() : rows.getFirst();
        if (input.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72 ||
                !security.passwords.matches(input.password(), (String) row.getOrDefault("password_hash",dummy)) || rows.isEmpty())
            throw new Problem(401, "Invalid credentials");
        return Map.of("token",security.issue(row.get("id").toString(), (String)row.get("role"), (String)row.get("customer_id")));
    }

    @GetMapping("/account")
    Map<String,Object> account(@AuthenticationPrincipal Jwt jwt) {
        return db.queryForMap("select id,username,customer_id,role,created_at from accounts where id=?",
                UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/customers/me")
    Map<String,Object> me(@AuthenticationPrincipal Jwt jwt) {
        return db.queryForMap("select id,display_name,created_at from customers where id=?", jwt.getClaimAsString("customer"));
    }

    @PutMapping("/customers/me")
    Map<String,Object> update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Profile input) {
        return db.queryForMap("update customers set display_name=? where id=? returning id,display_name,created_at",
                input.displayName(),jwt.getClaimAsString("customer"));
    }

    @GetMapping("/admin/customers")
    List<Map<String,Object>> customers(@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size, @RequestParam(defaultValue="desc") String sort) {
        return db.queryForList("select id,display_name,created_at from customers" + History.order(page,size,sort));
    }
}
