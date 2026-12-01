package com.shop.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StockChangeRequest(
        @NotNull Long productId,
        @NotNull @Min(1) Integer quantity,
        @Size(max = 255) String reason
) {
}
