package com.ecommerce.payment.domain.model;

/**
 * Double-entry ledger line types recorded for payment authorizations and refunds.
 */
public enum LedgerEntryType {
    DEBIT,
    CREDIT,
    REFUND
}
