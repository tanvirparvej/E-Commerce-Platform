package com.ecommerce.payment.domain.repository;

import com.ecommerce.payment.domain.model.PaymentLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for immutable double-entry {@link PaymentLedgerEntry} records.
 */
public interface PaymentLedgerRepository extends JpaRepository<PaymentLedgerEntry, UUID> {

    List<PaymentLedgerEntry> findByPaymentIdOrderByCreatedAtAsc(UUID paymentId);
}
