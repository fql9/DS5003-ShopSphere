package com.shop.service;

import com.shop.dto.CartItemDTO;
import com.shop.dto.CartSummaryResponse;
import com.shop.exception.InsufficientStockException;
import com.shop.exception.ResourceNotFoundException;
import com.shop.model.Cart;
import com.shop.model.Product;
import com.shop.repository.CartRepository;
import com.shop.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final OrderPricingService pricingService;

    /** Adds quantity to the user's line for the product (creating it if needed). */
    @Transactional
    public CartItemDTO addOrUpdate(Long userId, Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));

        Cart cart = cartRepository.findByUserIdAndProductId(userId, productId).orElseGet(() -> {
            Cart c = new Cart();
            c.setUserId(userId);
            c.setProductId(productId);
            c.setQuantity(0);
            return c;
        });
        int requested = cart.getQuantity() + quantity;
        requireStock(product, requested);
        cart.setQuantity(requested);
        cart = cartRepository.saveAndFlush(cart);
        return toItem(cart, product);
    }

    @Transactional
    public CartItemDTO updateQuantity(Long cartId, Long userId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        Cart cart = cartRepository.findByIdAndUserId(cartId, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Cart item", cartId));
        Product product = productRepository.findById(cart.getProductId())
                .orElseThrow(() -> ResourceNotFoundException.of("Product", cart.getProductId()));
        requireStock(product, quantity);
        cart.setQuantity(quantity);
        return toItem(cartRepository.saveAndFlush(cart), product);
    }

    @Transactional
    public void deleteItem(Long cartId, Long userId) {
        Cart cart = cartRepository.findByIdAndUserId(cartId, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Cart item", cartId));
        cartRepository.delete(cart);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartRepository.deleteAllByUserId(userId);
    }

    @Transactional(readOnly = true)
    public List<CartItemDTO> getByUserId(Long userId) {
        return cartRepository.findItemsByUserId(userId);
    }

    @Transactional(readOnly = true)
    public CartSummaryResponse getSummary(Long userId) {
        List<CartItemDTO> items = getByUserId(userId);
        BigDecimal subtotal = items.stream()
                .map(CartItemDTO::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        OrderPricingService.Pricing p = pricingService.compute(subtotal);
        return new CartSummaryResponse(items, p.subtotal(), p.shipping(), p.tax(), p.total(), p.currency());
    }

    @Transactional(readOnly = true)
    public List<Cart> getRawCartItems(Long userId) {
        return cartRepository.findByUserIdOrderByIdAsc(userId);
    }

    private static void requireStock(Product product, int requested) {
        int available = product.getQuantity() == null ? 0 : product.getQuantity();
        if (requested > available) {
            throw new InsufficientStockException(product.getId(), product.getName(), available, requested);
        }
    }

    private static CartItemDTO toItem(Cart c, Product p) {
        return new CartItemDTO(c.getId(), p.getId(), p.getName(), p.getPrice(), p.getImageUrl(),
                c.getQuantity(), p.getQuantity());
    }
}
