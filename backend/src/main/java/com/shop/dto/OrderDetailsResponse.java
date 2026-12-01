package com.shop.dto;

import java.util.List;

/** Shape {order, items} matches what the frontend already consumes. */
public record OrderDetailsResponse(OrderResponse order, List<OrderItemResponse> items) {
}
