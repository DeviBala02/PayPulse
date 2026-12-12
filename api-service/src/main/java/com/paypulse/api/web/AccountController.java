package com.paypulse.api.web;

import com.paypulse.api.repo.AccountRepository;
import com.paypulse.api.security.AuthUtil;
import com.paypulse.api.web.dto.AccountResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    private final AccountRepository accounts;

    public AccountController(AccountRepository accounts) { this.accounts = accounts; }

    @GetMapping
    public List<AccountResponse> list(Authentication auth) {
        var rows = AuthUtil.isStaff(auth) ? accounts.findAll() : accounts.findByOwnerUsername(auth.getName());
        return rows.stream().map(AccountResponse::from).toList();
    }
}
