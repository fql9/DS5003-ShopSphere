package com.shop.service;

import com.shop.dto.CartItemDTO;
import com.shop.model.Cart;
import com.shop.model.Product;
import com.shop.repository.CartRepository;
import com.shop.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;

    public void addOrUpdate(Long userId, Long productId, int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be greater than zero");
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));
        Optional<Cart> existing = cartRepository.findByUserIdAndProductId(userId, productId);
        int requestedTotal = existing.map(c -> c.getQuantity() + quantity).orElse(quantity);
        if (product.getQuantity() == null || requestedTotal > product.getQuantity()) {
            throw new IllegalArgumentException("Requested quantity exceeds available stock");
        }
        Cart cart = existing.orElseGet(Cart::new);
        cart.setUserId(userId);
        cart.setProductId(productId);
        cart.setQuantity(existing.isPresent() ? cart.getQuantity() + quantity : quantity);
        cartRepository.save(cart);
    }

    public List<CartItemDTO> getByUserId(Long userId) {
        return cartRepository.findByUserId(userId).stream().map(c -> {
            Product p = productRepository.findById(c.getProductId()).orElse(null);
            if (p == null) return null;
            return new CartItemDTO(c.getId(), p.getId(), p.getName(), p.getPrice(), p.getImageUrl(), c.getQuantity());
        }).filter(i -> i != null).collect(Collectors.toList());
    }

    public boolean updateQuantity(Long cartId, Long userId, int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be greater than zero");
        return cartRepository.findByIdAndUserId(cartId, userId).map(c -> {
            Product product = productRepository.findById(c.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found"));
            if (product.getQuantity() == null || quantity > product.getQuantity()) {
                throw new IllegalArgumentException("Requested quantity exceeds available stock");
            }
            c.setQuantity(quantity);
            cartRepository.save(c);
            return true;
        }).orElse(false);
    }

    public boolean deleteItem(Long cartId, Long userId) {
        return cartRepository.findByIdAndUserId(cartId, userId).map(c -> {
            cartRepository.delete(c);
            return true;
        }).orElse(false);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartRepository.deleteByUserId(userId);
    }

    public List<Cart> getRawCartItems(Long userId) {
        return cartRepository.findByUserId(userId);
    }
}
