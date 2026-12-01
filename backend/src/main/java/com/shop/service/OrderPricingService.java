package com.shop.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Single source of truth for shipping / tax / total, used by cart summary and checkout. */
@Service
public class OrderPricingService {

    public record Pricing(BigDecimal subtotal, BigDecimal shipping, BigDecimal tax, BigDecimal total, String currency) {
    }

    private final String currency;
    private final BigDecimal taxRate;
    private final BigDecimal shippingFlat;
    private final BigDecimal freeShippingThreshold;

    public OrderPricingService(@Value("${app.pricing.currency:INR}") String currency,
                               @Value("${app.pricing.tax-rate:0.05}") BigDecimal taxRate,
                               @Value("${app.pricing.shipping-flat:99}") BigDecimal shippingFlat,
                               @Value("${app.pricing.free-shipping-threshold:2000}") BigDecimal freeShippingThreshold) {
        this.currency = currency;
        this.taxRate = taxRate;
        this.shippingFlat = shippingFlat.setScale(2, RoundingMode.HALF_UP);
        this.freeShippingThreshold = freeShippingThreshold;
    }

    public Pricing compute(BigDecimal subtotal) {
        BigDecimal sub = (subtotal == null ? BigDecimal.ZERO : subtotal).setScale(2, RoundingMode.HALF_UP);
        boolean empty = sub.signum() == 0;
        BigDecimal shipping = (empty || sub.compareTo(freeShippingThreshold) >= 0)
                ? BigDecimal.ZERO.setScale(2)
                : shippingFlat;
        BigDecimal tax = sub.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = sub.add(shipping).add(tax);
        return new Pricing(sub, shipping, tax, total, currency);
    }

    public String getCurrency() {
        return currency;
    }
}
