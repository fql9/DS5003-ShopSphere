package com.shop.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long orderId,
        Long productId,
        String productName,
        String imageUrl,
        int quantity,
        BigDecimal price,
        BigDecimal lineTotal
) {
}
