package com.ecommerce.notification.application.command;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Renders subject, in-app text, and HTML email bodies for supported notification templates.
 */
@Component
public class NotificationTemplateRenderer {

    public RenderedNotification renderUserRegistered(String email, String firstName, String lastName) {
        String greetingName = resolveName(firstName, lastName, email);
        String subject = "Welcome to E-Commerce Platform!";
        String inAppBody = "Welcome, " + greetingName + "! Your account has been created and is ready to shop.";
        String htmlBody = wrapHtml(
                subject,
                "<p>Hi " + escape(greetingName) + ",</p>"
                        + "<p>Welcome to <strong>E-Commerce Platform</strong>! Your account is active and ready to use.</p>"
        );
        return new RenderedNotification("USER_REGISTERED", subject, inAppBody, htmlBody);
    }

    public RenderedNotification renderOrderConfirmed(UUID orderId, String orderNumber, long totalCents, String currency) {
        String orderRef = resolveOrderRef(orderId, orderNumber);
        String formattedTotal = formatMoney(totalCents, currency);
        String subject = "Order Confirmed: " + orderRef;
        String inAppBody = "Your order " + orderRef + " has been confirmed (Total: " + formattedTotal + ").";
        String htmlBody = wrapHtml(
                subject,
                "<p>Great news! Your order <strong>" + escape(orderRef) + "</strong> has been confirmed.</p>"
                        + "<p>Total charged: <strong>" + escape(formattedTotal) + "</strong>.</p>"
        );
        return new RenderedNotification("ORDER_CONFIRMED", subject, inAppBody, htmlBody);
    }

    public RenderedNotification renderOrderCancelled(UUID orderId, String orderNumber, String reason) {
        String orderRef = resolveOrderRef(orderId, orderNumber);
        String cleanReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Order cancelled";
        String subject = "Order Cancelled: " + orderRef;
        String inAppBody = "Your order " + orderRef + " was cancelled. Reason: " + cleanReason + ".";
        String htmlBody = wrapHtml(
                subject,
                "<p>Your order <strong>" + escape(orderRef) + "</strong> has been cancelled.</p>"
                        + "<p>Reason: " + escape(cleanReason) + "</p>"
        );
        return new RenderedNotification("ORDER_CANCELLED", subject, inAppBody, htmlBody);
    }

    public RenderedNotification renderPaymentFailed(UUID orderId, String orderNumber, String reason) {
        String orderRef = resolveOrderRef(orderId, orderNumber);
        String cleanReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Payment authorization declined";
        String subject = "Payment Failed for Order " + orderRef;
        String inAppBody = "Payment failed for order " + orderRef + ". Reason: " + cleanReason + ".";
        String htmlBody = wrapHtml(
                subject,
                "<p>We could not process payment for order <strong>" + escape(orderRef) + "</strong>.</p>"
                        + "<p>Reason: " + escape(cleanReason) + "</p>"
        );
        return new RenderedNotification("PAYMENT_FAILED", subject, inAppBody, htmlBody);
    }

    public RenderedNotification renderShippingDispatched(UUID orderId, String trackingNumber, String carrier) {
        String orderRef = resolveOrderRef(orderId, null);
        String tracking = (trackingNumber != null && !trackingNumber.isBlank()) ? trackingNumber.trim() : "Pending";
        String carrierSuffix = (carrier != null && !carrier.isBlank()) ? " via " + carrier.trim() : "";
        String subject = "Your Order " + orderRef + " Has Shipped";
        String inAppBody = "Your order " + orderRef + " has been dispatched" + carrierSuffix
                + ". Tracking number: " + tracking + ".";
        String htmlBody = wrapHtml(
                subject,
                "<p>Your order <strong>" + escape(orderRef) + "</strong> has shipped" + escape(carrierSuffix) + "!</p>"
                        + "<p>Tracking number: <strong>" + escape(tracking) + "</strong></p>"
        );
        return new RenderedNotification("SHIPPING_DISPATCHED", subject, inAppBody, htmlBody);
    }

    public RenderedNotification renderShippingDelivered(UUID orderId, String trackingNumber, String carrier) {
        String orderRef = resolveOrderRef(orderId, null);
        String tracking = (trackingNumber != null && !trackingNumber.isBlank()) ? trackingNumber.trim() : "N/A";
        String carrierSuffix = (carrier != null && !carrier.isBlank()) ? " by " + carrier.trim() : "";
        String subject = "Your Order " + orderRef + " Has Been Delivered";
        String inAppBody = "Your order " + orderRef + " has been delivered" + carrierSuffix
                + ". Tracking number: " + tracking + ".";
        String htmlBody = wrapHtml(
                subject,
                "<p>Your order <strong>" + escape(orderRef) + "</strong> has been delivered" + escape(carrierSuffix) + ".</p>"
                        + "<p>Tracking number: <strong>" + escape(tracking) + "</strong></p>"
        );
        return new RenderedNotification("SHIPPING_DELIVERED", subject, inAppBody, htmlBody);
    }

    private static String resolveName(String firstName, String lastName, String email) {
        String first = firstName != null ? firstName.trim() : "";
        String last = lastName != null ? lastName.trim() : "";
        String full = (first + " " + last).trim();
        if (!full.isEmpty()) {
            return full;
        }
        return (email != null && !email.isBlank()) ? email.trim() : "Customer";
    }

    private static String resolveOrderRef(UUID orderId, String orderNumber) {
        if (orderNumber != null && !orderNumber.isBlank()) {
            return orderNumber.trim();
        }
        return orderId != null ? orderId.toString() : "UNKNOWN";
    }

    private static String formatMoney(long totalCents, String currency) {
        String curr = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "USD";
        BigDecimal amount = BigDecimal.valueOf(totalCents, 2).setScale(2, RoundingMode.HALF_UP);
        return curr + " " + amount.toPlainString();
    }

    private static String wrapHtml(String heading, String innerHtml) {
        return "<!DOCTYPE html><html><body style=\"font-family:Arial,sans-serif;color:#1f2937;\">"
                + "<h2>" + escape(heading) + "</h2>"
                + innerHtml
                + "<hr/><p style=\"font-size:12px;color:#6b7280;\">E-Commerce Platform Notifications</p>"
                + "</body></html>";
    }

    private static String escape(String value) {
        return HtmlUtils.htmlEscape(value != null ? value : "");
    }

    public record RenderedNotification(
            String templateCode,
            String subject,
            String inAppBody,
            String htmlBody
    ) {
    }
}
