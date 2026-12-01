package com.shop.event;

import java.math.BigDecimal;

public record OrderPlacedEvent(
        Long orderId,
        Long userId,
        String customerName,
        String customerEmail,
        BigDecimal totalAmount,
        String currency
) {
}
