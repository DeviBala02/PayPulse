package com.paypulse.api.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class PaymentTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "txn_id", nullable = false, unique = true, length = 40)
    private String txnId;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "created_by", nullable = false, length = 50)
    private String createdBy;

    @Column(name = "from_account", nullable = false, length = 30)
    private String fromAccount;

    @Column(name = "to_account", nullable = false, length = 30)
    private String toAccount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_mode", nullable = false, length = 20)
    private FailureMode failureMode;

    @Column(name = "failure_reason")
    private String failureReason;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PaymentTransaction() {}

    public static PaymentTransaction create(String createdBy, String idempotencyKey, String from, String to,
                                            BigDecimal amount, FailureMode mode) {
        PaymentTransaction t = new PaymentTransaction();
        t.txnId = "TX-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        t.createdBy = createdBy;
        t.idempotencyKey = idempotencyKey;
        t.fromAccount = from;
        t.toAccount = to;
        t.amount = amount;
        t.status = TransactionStatus.INITIATED;
        t.failureMode = mode;
        return t;
    }

    @PrePersist
    void onCreate() { createdAt = Instant.now(); updatedAt = createdAt; }

    @PreUpdate
    void onUpdate() { updatedAt = Instant.now(); }

    public void setStatus(TransactionStatus s) { this.status = s; }
    public void setFailureReason(String r) {
        this.failureReason = r != null && r.length() > 250 ? r.substring(0, 250) : r;
    }

    public String getTxnId() { return txnId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getCreatedBy() { return createdBy; }
    public String getFromAccount() { return fromAccount; }
    public String getToAccount() { return toAccount; }
    public BigDecimal getAmount() { return amount; }
    public TransactionStatus getStatus() { return status; }
    public FailureMode getFailureMode() { return failureMode; }
    public String getFailureReason() { return failureReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
