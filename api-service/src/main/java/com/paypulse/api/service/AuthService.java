package com.paypulse.api.service;

import com.paypulse.api.domain.User;
import com.paypulse.api.exception.ApiExceptions.TooManyRequestsException;
import com.paypulse.api.repo.UserRepository;
import com.paypulse.api.security.JwtService;
import com.paypulse.api.web.dto.LoginResponse;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.List;

@Service
public class AuthService {
    private static final int MAX_ATTEMPTS_PER_MINUTE = 10;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final StringRedisTemplate redis;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, StringRedisTemplate redis) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.redis = redis;
    }

    public LoginResponse login(String username, String password, String clientIp) {
        // Redis rate limit: at most 10 attempts per minute per (ip, username). Slows down password guessing.
        String key = "ratelimit:login:" + clientIp + ":" + username;
        Long attempts = redis.opsForValue().increment(key);
        if (attempts != null && attempts == 1) redis.expire(key, Duration.ofMinutes(1));
        if (attempts != null && attempts > MAX_ATTEMPTS_PER_MINUTE) {
            throw new TooManyRequestsException("Too many login attempts. Try again in a minute.");
        }

        User user = users.findByUsername(username)
                .filter(u -> encoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));   // same message for both cases
        String token = jwt.generate(user.getUsername(), user.getRoles());
        List<String> roles = user.getRoles().stream().map(Enum::name).sorted().toList();
        return new LoginResponse(token, jwt.getExpirationMinutes(), roles);
    }

    /** Logout = remember the token's id in Redis until it would have expired anyway. */
    public void logout(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) return;
        try {
            Claims c = jwt.parse(authorizationHeader.substring(7));
            long ttlMillis = c.getExpiration().getTime() - System.currentTimeMillis();
            if (ttlMillis > 0) {
                redis.opsForValue().set("jwt:blacklist:" + c.getId(), "1", Duration.ofMillis(ttlMillis));
            }
        } catch (JwtException | IllegalArgumentException ignored) {
            // already invalid, nothing to blacklist
        }
    }
}
