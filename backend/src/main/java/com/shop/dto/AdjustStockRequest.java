package com.shop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Sets stock to an absolute level. A reason is mandatory for audit purposes. */
public record AdjustStockRequest(
        @NotNull Long productId,
        @NotNull @Min(0) @JsonAlias("quantity") Integer newQuantity,
        @NotBlank @Size(max = 255) String reason
) {
}
