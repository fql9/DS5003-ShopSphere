package com.shop.controller;

import com.shop.dto.AddCartItemRequest;
import com.shop.dto.CartItemDTO;
import com.shop.dto.CartSummaryResponse;
import com.shop.dto.UpdateCartQuantityRequest;
import com.shop.security.ShopUserPrincipal;
import com.shop.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public List<CartItemDTO> getCart(@AuthenticationPrincipal ShopUserPrincipal user) {
        return cartService.getByUserId(user.getId());
    }

    @GetMapping("/summary")
    public CartSummaryResponse summary(@AuthenticationPrincipal ShopUserPrincipal user) {
        return cartService.getSummary(user.getId());
    }

    @PostMapping
    public ResponseEntity<CartItemDTO> add(@Valid @RequestBody AddCartItemRequest req,
                                           @AuthenticationPrincipal ShopUserPrincipal user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cartService.addOrUpdate(user.getId(), req.productId(), req.quantityOrDefault()));
    }

    @PutMapping("/{id}")
    public CartItemDTO updateQuantity(@PathVariable Long id,
                                      @Valid @RequestBody UpdateCartQuantityRequest req,
                                      @AuthenticationPrincipal ShopUserPrincipal user) {
        return cartService.updateQuantity(id, user.getId(), req.quantity());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal ShopUserPrincipal user) {
        cartService.deleteItem(id, user.getId());
        return ResponseEntity.noContent().build();
    }
}
