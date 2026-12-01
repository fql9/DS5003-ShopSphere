package com.shop.repository;

import com.shop.model.InventoryTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InventoryTransactionRepository extends JpaRepository<InventoryTransaction, Long> {
    List<InventoryTransaction> findByProductIdOrderByIdDesc(Long productId);

    List<InventoryTransaction> findAllByOrderByIdDesc();

    Page<InventoryTransaction> findAllByOrderByIdDesc(Pageable pageable);
}
