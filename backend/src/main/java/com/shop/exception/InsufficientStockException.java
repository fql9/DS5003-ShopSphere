package com.shop.exception;

public class InsufficientStockException extends RuntimeException {
    private final Long productId;
    private final int available;
    private final int requested;

    public InsufficientStockException(Long productId, String productName, int available, int requested) {
        super("Insufficient stock for " + (productName != null ? productName : "product " + productId)
                + ": requested " + requested + ", available " + available);
        this.productId = productId;
        this.available = available;
        this.requested = requested;
    }

    public Long getProductId() {
        return productId;
    }

    public int getAvailable() {
        return available;
    }

    public int getRequested() {
        return requested;
    }
}
