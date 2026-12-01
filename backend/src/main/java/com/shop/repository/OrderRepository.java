package com.shop.repository;

import com.shop.enums.OrderStatus;
import com.shop.enums.PaymentStatus;
import com.shop.model.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUserIdOrderByOrderDateDescIdDesc(Long userId);

    List<Order> findAllByOrderByOrderDateDescIdDesc();

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    Optional<Order> findByUserIdAndCheckoutKey(Long userId, String checkoutKey);

    /** Compare-and-set status change; returns 0 if another request already moved the order. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Order o SET o.status = :next WHERE o.id = :id AND o.status = :current")
    int updateStatusIfCurrent(@Param("id") Long id,
                              @Param("current") OrderStatus current,
                              @Param("next") OrderStatus next);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Order o SET o.paymentStatus = :next WHERE o.id = :id AND o.paymentStatus = :current")
    int updatePaymentStatusIfCurrent(@Param("id") Long id,
                                     @Param("current") PaymentStatus current,
                                     @Param("next") PaymentStatus next);
}
