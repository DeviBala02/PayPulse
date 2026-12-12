package com.paypulse.api.repo;

import com.paypulse.api.domain.Direction;
import com.paypulse.api.domain.PaymentTransaction;
import com.paypulse.api.domain.TransactionStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByTxnId(String txnId);
    Optional<PaymentTransaction> findByCreatedByAndIdempotencyKey(String createdBy, String idempotencyKey);
    List<PaymentTransaction> findByCreatedByOrderByCreatedAtDesc(String createdBy, Pageable pageable);
    List<PaymentTransaction> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<PaymentTransaction> findByStatusAndUpdatedAtBefore(TransactionStatus status, Instant before);

    @Query("select t.status, count(t) from PaymentTransaction t group by t.status")
    List<Object[]> countGroupedByStatus();

    @Query("select t from PaymentTransaction t where t.status = :status and not exists "
            + "(select 1 from LedgerEntry l where l.txnId = t.txnId and l.direction = :dir)")
    List<PaymentTransaction> findWithoutLedgerEntry(@Param("status") TransactionStatus status,
                                                    @Param("dir") Direction dir);
}
