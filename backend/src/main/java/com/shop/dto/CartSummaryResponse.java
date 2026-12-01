package com.shop.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartSummaryResponse(
        List<CartItemDTO> items,
        BigDecimal subtotal,
        BigDecimal shipping,
        BigDecimal tax,
        BigDecimal total,
        String currency
) {
}
