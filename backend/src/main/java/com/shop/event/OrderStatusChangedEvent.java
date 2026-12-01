package com.shop.event;

import com.shop.enums.OrderStatus;

public record OrderStatusChangedEvent(
        Long orderId,
        Long userId,
        String customerName,
        String customerEmail,
        OrderStatus oldStatus,
        OrderStatus newStatus
) {
}
