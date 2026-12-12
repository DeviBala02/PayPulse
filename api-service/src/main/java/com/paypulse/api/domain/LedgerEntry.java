package com.paypulse.api.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "txn_id", nullable = false, length = 40)
    private String txnId;

    @Column(name = "account_number", nullable = false, length = 30)
    private String accountNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Direction direction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntry() {}

    public LedgerEntry(String txnId, String accountNumber, Direction direction, BigDecimal amount) {
        this.txnId = txnId;
        this.accountNumber = accountNumber;
        this.direction = direction;
        this.amount = amount;
    }

    @PrePersist
    void onCreate() { createdAt = Instant.now(); }

    public String getTxnId() { return txnId; }
    public String getAccountNumber() { return accountNumber; }
    public Direction getDirection() { return direction; }
    public BigDecimal getAmount() { return amount; }
}
