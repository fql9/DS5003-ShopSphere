package com.shop.dto;

import com.shop.enums.InventoryTransactionType;

import java.time.LocalDateTime;

public record InventoryTransactionResponse(
        Long id,
        Long productId,
        String productName,
        InventoryTransactionType type,
        Integer quantity,
        Integer previousQuantity,
        Integer newQuantity,
        String reason,
        Long orderId,
        Long actorUserId,
        LocalDateTime createdAt
) {
}
