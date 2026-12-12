package com.paypulse.api.config;

import com.paypulse.api.domain.Account;
import com.paypulse.api.domain.Role;
import com.paypulse.api.domain.User;
import com.paypulse.api.repo.AccountRepository;
import com.paypulse.api.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.Set;

@Component
@ConditionalOnProperty(name = "paypulse.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final String password;

    public DataSeeder(UserRepository users, AccountRepository accounts, PasswordEncoder encoder,
                      @Value("${paypulse.seed.password}") String password) {
        this.users = users;
        this.accounts = accounts;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) return;
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("SEED_PASSWORD must be set when SEED_DEMO_DATA=true");
        }
        String hash = encoder.encode(password);
        users.save(new User("admin", hash, Set.of(Role.ADMIN)));
        users.save(new User("ops", hash, Set.of(Role.OPS_ENGINEER)));
        users.save(new User("merchant1", hash, Set.of(Role.MERCHANT)));
        users.save(new User("merchant2", hash, Set.of(Role.MERCHANT)));
        accounts.save(new Account("ACC-1001", "merchant1", new BigDecimal("100000.00")));
        accounts.save(new Account("ACC-1002", "merchant2", new BigDecimal("50000.00")));
    }
}
