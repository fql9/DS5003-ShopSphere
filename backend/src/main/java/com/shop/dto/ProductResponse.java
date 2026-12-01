package com.shop.dto;

import com.shop.model.Product;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        String name,
        String description,
        String category,
        BigDecimal price,
        BigDecimal mrp,
        Integer quantity,
        String imageUrl,
        LocalDateTime createdAt
) {
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getName(), p.getDescription(), p.getCategory(),
                p.getPrice(), p.getMrp(), p.getQuantity(), p.getImageUrl(), p.getCreatedAt());
    }
}
