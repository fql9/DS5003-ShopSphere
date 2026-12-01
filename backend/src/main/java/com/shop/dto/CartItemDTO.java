package com.shop.dto;

import java.math.BigDecimal;

/** Field names are kept stable for the existing frontend. Also used as a JPQL constructor projection. */
public record CartItemDTO(
        Long cartId,
        Long productId,
        String productName,
        BigDecimal price,
        String imageUrl,
        int quantity,
        Integer stock
) {
    public BigDecimal getLineTotal() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }
}
