package com.ecommerce.order.domain.model;

import com.ecommerce.common.exception.BusinessRuleException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Write-side Order aggregate root stored in the normalized orders table.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private OrderStatus status;

    @Column(name = "subtotal_cents", nullable = false)
    private long subtotalCents;

    @Column(name = "tax_cents", nullable = false)
    private long taxCents;

    @Column(name = "shipping_cents", nullable = false)
    private long shippingCents;

    @Column(name = "discount_cents", nullable = false)
    private long discountCents;

    @Column(name = "total_cents", nullable = false)
    private long totalCents;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "shipping_address_json", nullable = false, columnDefinition = "jsonb")
    private String shippingAddressJson;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    private Order(
            UUID id,
            String orderNumber,
            UUID userId,
            long subtotalCents,
            long taxCents,
            long shippingCents,
            long discountCents,
            long totalCents,
            String currency,
            String shippingAddressJson,
            String idempotencyKey
    ) {
        Instant now = Instant.now();
        this.id = id;
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.status = OrderStatus.PENDING;
        this.subtotalCents = subtotalCents;
        this.taxCents = taxCents;
        this.shippingCents = shippingCents;
        this.discountCents = discountCents;
        this.totalCents = totalCents;
        this.currency = currency;
        this.shippingAddressJson = shippingAddressJson;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static Order create(
            UUID id,
            String orderNumber,
            UUID userId,
            long subtotalCents,
            long taxCents,
            long shippingCents,
            long discountCents,
            String currency,
            String shippingAddressJson,
            String idempotencyKey
    ) {
        long totalCents = Math.max(0L, subtotalCents + taxCents + shippingCents - discountCents);
        return new Order(
                id != null ? id : UUID.randomUUID(),
                orderNumber,
                userId,
                subtotalCents,
                taxCents,
                shippingCents,
                discountCents,
                totalCents,
                currency,
                shippingAddressJson,
                idempotencyKey
        );
    }

    public void addItem(OrderItem item) {
        item.attachTo(this);
        this.items.add(item);
    }

    public void markInventoryReserved() {
        if (this.status != OrderStatus.PENDING) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Cannot mark inventory reserved when order status is " + this.status
            );
        }
        this.status = OrderStatus.INVENTORY_RESERVED;
        this.updatedAt = Instant.now();
    }

    public void markConfirmed() {
        if (this.status != OrderStatus.INVENTORY_RESERVED && this.status != OrderStatus.PENDING) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Cannot confirm order when order status is " + this.status
            );
        }
        this.status = OrderStatus.CONFIRMED;
        this.updatedAt = Instant.now();
    }

    public void markShipped() {
        if (this.status != OrderStatus.CONFIRMED) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Cannot mark order shipped when order status is " + this.status
            );
        }
        this.status = OrderStatus.SHIPPED;
        this.updatedAt = Instant.now();
    }

    public void markDelivered() {
        if (this.status != OrderStatus.SHIPPED && this.status != OrderStatus.CONFIRMED) {
            throw new BusinessRuleException(
                    "INVALID_ORDER_STATE",
                    "Cannot mark order delivered when order status is " + this.status
            );
        }
        this.status = OrderStatus.DELIVERED;
        this.updatedAt = Instant.now();
    }

    /**
     * Cancels the order if it has not yet been shipped or already cancelled.
     *
     * @return the status prior to cancellation so the Saga orchestrator can schedule compensations
     */
    public OrderStatus cancelByUser(String reason) {
        if (this.status == OrderStatus.SHIPPED || this.status == OrderStatus.DELIVERED) {
            throw new BusinessRuleException(
                    "ORDER_CANNOT_BE_CANCELLED",
                    "Cannot cancel order in status " + this.status
            );
        }
        if (this.status.isCancelled()) {
            throw new BusinessRuleException(
                    "ORDER_ALREADY_CANCELLED",
                    "Order is already cancelled with status " + this.status
            );
        }
        OrderStatus previous = this.status;
        this.status = OrderStatus.CANCELLED;
        this.failureReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Cancelled by customer";
        this.updatedAt = Instant.now();
        return previous;
    }

    public void cancelOutOfStock(String reason) {
        if (this.status.isCancelled()) {
            return;
        }
        this.status = OrderStatus.CANCELLED_OUT_OF_STOCK;
        this.failureReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Insufficient inventory";
        this.updatedAt = Instant.now();
    }

    public void cancelPaymentFailed(String reason) {
        if (this.status.isCancelled()) {
            return;
        }
        this.status = OrderStatus.CANCELLED_PAYMENT_FAILED;
        this.failureReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Payment authorization failed";
        this.updatedAt = Instant.now();
    }

    public int getTotalItemQuantity() {
        return items.stream().mapToInt(OrderItem::getQuantity).sum();
    }

    public UUID getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public UUID getUserId() {
        return userId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public long getSubtotalCents() {
        return subtotalCents;
    }

    public long getTaxCents() {
        return taxCents;
    }

    public long getShippingCents() {
        return shippingCents;
    }

    public long getDiscountCents() {
        return discountCents;
    }

    public long getTotalCents() {
        return totalCents;
    }

    public String getCurrency() {
        return currency;
    }

    public String getShippingAddressJson() {
        return shippingAddressJson;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
