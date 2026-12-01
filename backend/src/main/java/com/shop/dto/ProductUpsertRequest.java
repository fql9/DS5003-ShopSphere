package com.shop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Create/update payload. {@code initialQuantity} is honoured on create only (recorded as an
 * OPENING_BALANCE ledger entry); updates never touch stock - use the inventory endpoints.
 */
public record ProductUpsertRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 5000) String description,
        @NotBlank @Pattern(regexp = "Electronics|Fashion|Home", message = "must be one of Electronics, Fashion, Home")
        String category,
        @NotNull @DecimalMin("0.00") BigDecimal price,
        @NotNull @DecimalMin("0.00") BigDecimal mrp,
        @Size(max = 512) String imageUrl,
        @Min(0) @JsonAlias("quantity") Integer initialQuantity
) {
}
