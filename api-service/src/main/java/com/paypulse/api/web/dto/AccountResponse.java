package com.paypulse.api.web.dto;

import com.paypulse.api.domain.Account;
import java.math.BigDecimal;

public record AccountResponse(String accountNumber, String owner, BigDecimal balance) {
    public static AccountResponse from(Account a) {
        return new AccountResponse(a.getAccountNumber(), a.getOwnerUsername(), a.getBalance());
    }
}
