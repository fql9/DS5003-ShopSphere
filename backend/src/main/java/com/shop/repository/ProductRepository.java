package com.shop.repository;

import com.shop.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findAllByOrderByIdAsc();

    List<Product> findAllByOrderByNameAscIdAsc();

    List<Product> findByCategoryOrderByNameAscIdAsc(String category);

    @Query("""
            SELECT p FROM Product p
            WHERE LOWER(p.name) LIKE CONCAT('%', LOWER(:query), '%')
               OR LOWER(COALESCE(p.description, '')) LIKE CONCAT('%', LOWER(:query), '%')
            ORDER BY p.name ASC, p.id ASC
            """)
    List<Product> searchByText(@Param("query") String query);

    @Query("""
            SELECT p FROM Product p
            WHERE p.category = :category
              AND (LOWER(p.name) LIKE CONCAT('%', LOWER(:query), '%')
                   OR LOWER(COALESCE(p.description, '')) LIKE CONCAT('%', LOWER(:query), '%'))
            ORDER BY p.name ASC, p.id ASC
            """)
    List<Product> searchByCategoryAndText(@Param("category") String category,
                                          @Param("query") String query);

    long countByQuantityLessThanEqual(int quantity);

    /** Atomic guarded decrement; returns 0 rows when stock is insufficient. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Product p SET p.quantity = p.quantity - :qty WHERE p.id = :id AND p.quantity >= :qty")
    int decrementStock(@Param("id") Long id, @Param("qty") Integer qty);

    /**
     * Atomic signed adjustment. Matches 0 rows if the product does not exist or the
     * resulting quantity would be negative.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Product p SET p.quantity = p.quantity + :delta WHERE p.id = :id AND p.quantity + :delta >= 0")
    int adjustStockIfNonNegative(@Param("id") Long id, @Param("delta") int delta);

    /** Scalar read that always hits the database (bypasses the persistence context). */
    @Query("SELECT p.quantity FROM Product p WHERE p.id = :id")
    Optional<Integer> findQuantityById(@Param("id") Long id);
}
