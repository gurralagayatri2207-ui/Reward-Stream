package com.rewardstream;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class Security {
    static final String ISSUER = "rewardstream";
    final JwtEncoder encoder;
    final JwtDecoder decoder;
    final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(12);

    Security(@Value("${jwt.secret}") String secret) {
        if (secret.length() < 32 || secret.startsWith("CHANGE_ME") || secret.isBlank())
            throw new IllegalArgumentException("Configure a random JWT signing secret");
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        var verifier = NimbusJwtDecoder.withSecretKey(key).build();
        verifier.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, java.util.Objects::nonNull)));
        decoder = verifier;
    }

    String issue(String account, String role, String customer) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(ISSUER).subject(account)
                .issuedAt(now).expiresAt(now.plusSeconds(900)).claim("scope", role);
        if (customer != null) claims.claim("customer", customer);
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
    }

    @Bean
    SecurityFilterChain routes(HttpSecurity http) throws Exception {
        return http.csrf(c -> c.disable()) // bearer header only, no cookie authentication
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(
                        "default-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'none'")))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/", "/index.html", "/app.js", "/style.css", "/actuator/health").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/login", "/api/register").permitAll()
                        .requestMatchers("/api/admin/**").hasAuthority("SCOPE_ADMIN")
                        .requestMatchers("/api/account").authenticated()
                        .requestMatchers("/api/**").hasAuthority("SCOPE_CUSTOMER")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.decoder(decoder))
                        .authenticationEntryPoint((req,res,e) -> error(res,401))
                        .accessDeniedHandler((req,res,e) -> error(res,403)))
                .exceptionHandling(e -> e.authenticationEntryPoint((req,res,x) -> error(res,401))
                        .accessDeniedHandler((req,res,x) -> error(res,403))).build();
    }

    private static void error(HttpServletResponse res, int status) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.getWriter().write(status == 401 ? "{\"error\":\"Sign in required\"}" : "{\"error\":\"Forbidden\"}");
    }
}
