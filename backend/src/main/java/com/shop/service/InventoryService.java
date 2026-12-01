package com.shop.service;

import com.shop.dto.InventoryTransactionResponse;
import com.shop.enums.InventoryTransactionType;
import com.shop.exception.InsufficientStockException;
import com.shop.exception.ResourceNotFoundException;
import com.shop.model.InventoryTransaction;
import com.shop.model.Product;
import com.shop.repository.InventoryTransactionRepository;
import com.shop.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The only component allowed to change products.quantity after creation.
 * Every change is an atomic guarded SQL update plus a ledger row in the same transaction.
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private static final Set<InventoryTransactionType> INBOUND = Set.of(
            InventoryTransactionType.OPENING_BALANCE,
            InventoryTransactionType.STOCK_IN,
            InventoryTransactionType.RETURN);

    private final ProductRepository productRepository;
    private final InventoryTransactionRepository ledger;

    // ---- public operations -------------------------------------------------

    @Transactional
    public InventoryTransaction openingBalance(Long productId, int quantity, Long actorUserId) {
        return applyMutation(productId, InventoryTransactionType.OPENING_BALANCE, quantity,
                "Opening balance", null, actorUserId);
    }

    @Transactional
    public InventoryTransaction addStock(Long productId, int quantity, String reason, Long actorUserId) {
        return applyMutation(productId, InventoryTransactionType.STOCK_IN, quantity, reason, null, actorUserId);
    }

    @Transactional
    public InventoryTransaction removeStock(Long productId, int quantity, String reason, Long actorUserId) {
        return applyMutation(productId, InventoryTransactionType.STOCK_OUT, quantity, reason, null, actorUserId);
    }

    /** Manual (non-order) customer return / restock. */
    @Transactional
    public InventoryTransaction returnStock(Long productId, int quantity, String reason, Long actorUserId) {
        return applyMutation(productId, InventoryTransactionType.RETURN, quantity, reason, null, actorUserId);
    }

    @Transactional
    public InventoryTransaction recordSale(Long orderId, Long productId, int quantity, Long actorUserId) {
        return applyMutation(productId, InventoryTransactionType.SALE, quantity,
                "Order #" + orderId, orderId, actorUserId);
    }

    @Transactional
    public InventoryTransaction recordReturn(Long orderId, Long productId, int quantity, Long actorUserId) {
        return applyMutation(productId, InventoryTransactionType.RETURN, quantity,
                "Order #" + orderId + " cancelled", orderId, actorUserId);
    }

    /** Sets stock to an absolute level. Rejects no-op adjustments. */
    @Transactional
    public InventoryTransaction adjustStock(Long productId, int newQuantity, String reason, Long actorUserId) {
        if (newQuantity < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        int current = productRepository.findQuantityById(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));
        int delta = newQuantity - current;
        if (delta == 0) {
            throw new IllegalArgumentException("Adjustment is a no-op: stock is already " + current);
        }
        return applyDelta(productId, InventoryTransactionType.ADJUSTMENT, delta, reason, null, actorUserId);
    }

    // ---- core --------------------------------------------------------------

    /**
     * Applies a typed movement. Direction is derived from the type: OPENING_BALANCE/STOCK_IN/RETURN
     * add stock; STOCK_OUT/SALE remove it. ADJUSTMENT must go through {@link #adjustStock}.
     */
    @Transactional
    public InventoryTransaction applyMutation(Long productId, InventoryTransactionType type, int quantity,
                                              String reason, Long orderId, Long actorUserId) {
        if (type == InventoryTransactionType.ADJUSTMENT) {
            throw new IllegalArgumentException("Use adjustStock for ADJUSTMENT");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }
        int delta = INBOUND.contains(type) ? quantity : -quantity;
        return applyDelta(productId, type, delta, reason, orderId, actorUserId);
    }

    private InventoryTransaction applyDelta(Long productId, InventoryTransactionType type, int delta,
                                            String reason, Long orderId, Long actorUserId) {
        int updated = productRepository.adjustStockIfNonNegative(productId, delta);
        if (updated == 0) {
            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));
            throw new InsufficientStockException(productId, product.getName(),
                    product.getQuantity() == null ? 0 : product.getQuantity(), Math.abs(delta));
        }
        int newQty = productRepository.findQuantityById(productId)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", productId));

        InventoryTransaction tx = new InventoryTransaction();
        tx.setProductId(productId);
        tx.setType(type);
        tx.setQuantity(Math.abs(delta));
        tx.setPreviousQuantity(newQty - delta);
        tx.setNewQuantity(newQty);
        tx.setReason(reason == null || reason.isBlank() ? null : reason.trim());
        tx.setOrderId(orderId);
        tx.setActorUserId(actorUserId);
        return ledger.saveAndFlush(tx);
    }

    // ---- reads -------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Product> getInventoryProducts() {
        return productRepository.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public List<InventoryTransactionResponse> getAllTransactions() {
        return toResponses(ledger.findAllByOrderByIdDesc());
    }

    @Transactional(readOnly = true)
    public Page<InventoryTransactionResponse> getTransactionsPage(Pageable pageable) {
        Page<InventoryTransaction> page = ledger.findAllByOrderByIdDesc(pageable);
        List<InventoryTransactionResponse> content = toResponses(page.getContent());
        return new org.springframework.data.domain.PageImpl<>(content, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public List<InventoryTransactionResponse> getProductHistory(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw ResourceNotFoundException.of("Product", productId);
        }
        return toResponses(ledger.findByProductIdOrderByIdDesc(productId));
    }

    public InventoryTransactionResponse toResponse(InventoryTransaction t) {
        return toResponses(List.of(t)).get(0);
    }

    public List<InventoryTransactionResponse> toResponses(List<InventoryTransaction> txs) {
        Set<Long> ids = txs.stream().map(InventoryTransaction::getProductId).collect(Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        productRepository.findAllById(ids).forEach(p -> names.put(p.getId(), p.getName()));
        return txs.stream().map(t -> new InventoryTransactionResponse(
                t.getId(), t.getProductId(), names.get(t.getProductId()), t.getType(), t.getQuantity(),
                t.getPreviousQuantity(), t.getNewQuantity(), t.getReason(), t.getOrderId(),
                t.getActorUserId(), t.getCreatedAt())).toList();
    }
}
