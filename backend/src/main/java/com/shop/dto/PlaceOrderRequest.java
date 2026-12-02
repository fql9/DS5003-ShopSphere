package com.shop.dto;

import com.shop.enums.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PlaceOrderRequest(
        @NotBlank @Size(max = 512) String shippingAddress,
        @NotNull PaymentMethod paymentMethod,
        /** Client-generated idempotency key (e.g. a UUID). Replays return the original order. */
        @NotBlank
        @Size(max = 64)
        @Pattern(regexp = "^[A-Za-z0-9._:-]+$", message = "may only contain letters, digits and . _ : -")
        String checkoutKey
) {
}
