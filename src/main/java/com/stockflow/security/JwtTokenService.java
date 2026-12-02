package com.stockflow.security;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private static final String ISSUER = "stockflow-api";

    private final JwtEncoder jwtEncoder;
    private final Duration ttl;

    public JwtTokenService(
            JwtEncoder jwtEncoder,
            @Value("${security.jwt.ttl-seconds:900}") long ttlSeconds) {
        this.jwtEncoder = jwtEncoder;
        this.ttl = Duration.ofSeconds(ttlSeconds);
        if (ttlSeconds < 60 || ttlSeconds > 86_400) {
            throw new IllegalArgumentException("security.jwt.ttl-seconds deve ficar entre 60 e 86400.");
        }
    }

    public TokenResponse issue(UserDetails user) {
        Instant now = Instant.now();
        List<String> roles = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .toList();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .subject(user.getUsername())
                .claim("roles", roles)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        AppRole role = roles.stream().map(AppRole::valueOf).findFirst().orElseThrow();
        return new TokenResponse(token, "Bearer", ttl.toSeconds(), role);
    }
}
