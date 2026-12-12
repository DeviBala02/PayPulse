package com.paypulse.api.security;

import com.paypulse.api.domain.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private static final String SECRET = "0123456789abcdef0123456789abcdef-test-secret";

    @Test
    void generatedTokenCanBeParsed() {
        JwtService jwt = new JwtService(SECRET, 5);
        String token = jwt.generate("alice", List.of(Role.MERCHANT));
        Claims claims = jwt.parse(token);
        assertEquals("alice", claims.getSubject());
        assertEquals(List.of("MERCHANT"), claims.get("roles", List.class));
        assertNotNull(claims.getId());
    }

    @Test
    void shortSecretIsRejected() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 5));
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = new JwtService(SECRET, 5).generate("alice", List.of(Role.ADMIN));
        JwtService other = new JwtService("a-completely-different-secret-of-32-chars!!", 5);
        assertThrows(JwtException.class, () -> other.parse(token));
    }
}
