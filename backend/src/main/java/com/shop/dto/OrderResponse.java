package com.shop.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.shop.enums.OrderStatus;
import com.shop.enums.PaymentMethod;
import com.shop.enums.PaymentStatus;
import com.shop.model.Order;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OrderResponse(
        Long id,
        Long userId,
        String customerName,
        String customerEmail,
        BigDecimal subtotal,
        BigDecimal shipping,
        BigDecimal tax,
        BigDecimal totalAmount,
        String currency,
        OrderStatus status,
        LocalDateTime orderDate,
        String shippingAddress,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        String checkoutKey
) {
    public static OrderResponse from(Order o) {
        return from(o, null, null);
    }

    public static OrderResponse from(Order o, String customerName, String customerEmail) {
        return new OrderResponse(o.getId(), o.getUserId(), customerName, customerEmail,
                o.getSubtotal(), o.getShipping(), o.getTax(), o.getTotalAmount(), o.getCurrency(),
                o.getStatus(), o.getOrderDate(), o.getShippingAddress(),
                o.getPaymentMethod(), o.getPaymentStatus(), o.getCheckoutKey());
    }
}
