package com.shop.repository;

import com.shop.dto.CartItemDTO;
import com.shop.model.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {
    List<Cart> findByUserIdOrderByIdAsc(Long userId);

    Optional<Cart> findByUserIdAndProductId(Long userId, Long productId);

    Optional<Cart> findByIdAndUserId(Long id, Long userId);

    /** Single join query - no N+1 product lookups. */
    @Query("""
            SELECT new com.shop.dto.CartItemDTO(c.id, p.id, p.name, p.price, p.imageUrl, c.quantity, p.quantity)
            FROM Cart c JOIN Product p ON p.id = c.productId
            WHERE c.userId = :userId
            ORDER BY c.id
            """)
    List<CartItemDTO> findItemsByUserId(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Cart c WHERE c.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
