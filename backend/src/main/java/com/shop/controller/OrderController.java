package com.shop.controller;

import com.shop.dto.OrderDetailsResponse;
import com.shop.dto.OrderResponse;
import com.shop.dto.PlaceOrderRequest;
import com.shop.security.ShopUserPrincipal;
import com.shop.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderDetailsResponse> place(@Valid @RequestBody PlaceOrderRequest req,
                                                      @AuthenticationPrincipal ShopUserPrincipal user) {
        OrderDetailsResponse details = orderService.placeOrder(user.getId(), req);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(details.order().id()).toUri();
        return ResponseEntity.created(location).body(details);
    }

    @GetMapping
    public List<OrderResponse> myOrders(@AuthenticationPrincipal ShopUserPrincipal user) {
        return orderService.getByUserId(user.getId());
    }

    @GetMapping("/{id}")
    public OrderDetailsResponse details(@PathVariable Long id, @AuthenticationPrincipal ShopUserPrincipal user) {
        return orderService.getOrderDetails(id, user.getId());
    }
}
