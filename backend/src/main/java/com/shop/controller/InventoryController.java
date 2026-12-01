package com.shop.controller;

import com.shop.model.InventoryTransaction;
import com.shop.model.Product;
import com.shop.service.InventoryService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    private ResponseEntity<?> requireAdmin(HttpSession session) {
        if (session == null || session.getAttribute("userId") == null) {
            return ResponseEntity.status(HttpServletResponse.SC_UNAUTHORIZED).body("Please login first");
        }
        if (!"ADMIN".equals(session.getAttribute("role"))) {
            return ResponseEntity.status(HttpServletResponse.SC_FORBIDDEN).body("Access denied");
        }
        return null;
    }

    // ==========================================
    // CURRENT INVENTORY / PRODUCTS
    // ==========================================

    @GetMapping("/products")
    public ResponseEntity<?> getInventoryProducts(HttpSession session) {
        ResponseEntity<?> denied = requireAdmin(session);
        if (denied != null) return denied;
        return ResponseEntity.ok(inventoryService.getInventoryProducts());
    }

    // ==========================================
    // INVENTORY TRANSACTION HISTORY
    // ==========================================

    @GetMapping
    public ResponseEntity<?> getAll(HttpSession session) {
        ResponseEntity<?> denied = requireAdmin(session);
        if (denied != null) return denied;
        return ResponseEntity.ok(inventoryService.getAllTransactions());
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<?> getProductHistory(
            @PathVariable Long productId,
            HttpSession session
    ) {
        ResponseEntity<?> denied = requireAdmin(session);
        if (denied != null) return denied;
        return ResponseEntity.ok(inventoryService.getProductHistory(productId));
    }

    // ==========================================
    // STOCK IN
    // ==========================================

    @PostMapping("/stock-in")
    public ResponseEntity<?> stockIn(
            @RequestBody StockRequest request,
            HttpSession session
    ) {
        ResponseEntity<?> denied = requireAdmin(session);
        if (denied != null) return denied;
        return ResponseEntity.ok(
                inventoryService.addStock(
                        request.getProductId(),
                        request.getQuantity(),
                        request.getReason()
                )
        );
    }

    // ==========================================
    // STOCK OUT
    // ==========================================

    @PostMapping("/stock-out")
    public ResponseEntity<?> stockOut(
            @RequestBody StockRequest request,
            HttpSession session
    ) {
        ResponseEntity<?> denied = requireAdmin(session);
        if (denied != null) return denied;
        return ResponseEntity.ok(
                inventoryService.removeStock(
                        request.getProductId(),
                        request.getQuantity(),
                        request.getReason()
                )
        );
    }

    // ==========================================
    // RETURN
    // ==========================================

    @PostMapping("/return")
    public ResponseEntity<?> returnStock(
            @RequestBody StockRequest request,
            HttpSession session
    ) {
        ResponseEntity<?> denied = requireAdmin(session);
        if (denied != null) return denied;
        return ResponseEntity.ok(
                inventoryService.returnStock(
                        request.getProductId(),
                        request.getQuantity(),
                        request.getReason()
                )
        );
    }

    // ==========================================
    // ADJUST
    // ==========================================

    @PostMapping("/adjust")
    public ResponseEntity<?> adjust(
            @RequestBody AdjustRequest request,
            HttpSession session
    ) {
        ResponseEntity<?> denied = requireAdmin(session);
        if (denied != null) return denied;
        return ResponseEntity.ok(
                inventoryService.adjustStock(
                        request.getProductId(),
                        request.getQuantity(),
                        request.getReason()
                )
        );
    }

    @Data
    public static class StockRequest {

        private Long productId;
        private Integer quantity;
        private String reason;
    }

    @Data
    public static class AdjustRequest {

        private Long productId;
        private Integer quantity;
        private String reason;
    }
}