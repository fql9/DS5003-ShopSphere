package com.shop.exception;

import com.shop.enums.OrderStatus;

import java.util.Set;

public class InvalidOrderTransitionException extends RuntimeException {
    private final OrderStatus from;
    private final OrderStatus to;
    private final Set<OrderStatus> allowed;

    public InvalidOrderTransitionException(OrderStatus from, OrderStatus to) {
        super("Cannot change order status from " + from + " to " + to
                + (from.allowedTransitions().isEmpty()
                ? " (" + from + " is a final state)"
                : "; allowed: " + from.allowedTransitions()));
        this.from = from;
        this.to = to;
        this.allowed = from.allowedTransitions();
    }

    public OrderStatus getFrom() {
        return from;
    }

    public OrderStatus getTo() {
        return to;
    }

    public Set<OrderStatus> getAllowed() {
        return allowed;
    }
}
