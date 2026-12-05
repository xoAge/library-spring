package io.github.xoage.library.security;

import io.github.xoage.library.model.AppUser;
import io.github.xoage.library.model.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Duration;
import java.time.Instant;

import javax.crypto.SecretKey;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";

    private final JwtConfig config = new JwtConfig();
    private final SecretKey key = config.jwtSecretKey(SECRET);
    private final JwtDecoder decoder = config.jwtDecoder(key);
    private final AppUser admin = new AppUser(1, "andrey", "hash", Role.ADMIN);

    private JwtService service(long ttlMinutes) {
        return new JwtService(config.jwtEncoder(key), ttlMinutes);
    }

    @Test
    void issuedToken_containsUsernameAndRole() {
        String token = service(60).issue(admin);

        Jwt jwt = decoder.decode(token);

        assertEquals("andrey", jwt.getSubject());
        assertEquals("ADMIN", jwt.getClaimAsString("role"));
        assertTrue(jwt.getExpiresAt().isAfter(jwt.getIssuedAt()));
    }

    @Test
    void tamperedToken_isRejected() {
        String[] parts = service(60).issue(admin).split("\\.");
        // портим первый символ подписи
        char first = parts[2].charAt(0);
        String tampered = parts[0] + "." + parts[1] + "." + (first == 'A' ? 'B' : 'A') + parts[2].substring(1);

        assertThrows(JwtException.class, () -> decoder.decode(tampered));
    }


    @Test
    void tokenSignedWithOtherSecret_isRejected() {
        SecretKey otherKey = config.jwtSecretKey("other-secret-other-secret-other-secret");
        String token = new JwtService(config.jwtEncoder(otherKey), 60).issue(admin);

        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void expiredToken_isRejected() {
        // выпущен 2 часа назад, истёк час назад (больше допустимого сдвига часов в 60 секунд)
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("andrey")
                .issuedAt(now.minus(Duration.ofHours(2)))
                .expiresAt(now.minus(Duration.ofHours(1)))
                .claim("role", "ADMIN")
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = config.jwtEncoder(key)
                .encode(JwtEncoderParameters.from(header, claims))
                .getTokenValue();

        assertThrows(JwtException.class, () -> decoder.decode(token));
    }

    @Test
    void shortSecret_failsFast() {
        assertThrows(IllegalStateException.class, () -> config.jwtSecretKey("short"));
    }
}
