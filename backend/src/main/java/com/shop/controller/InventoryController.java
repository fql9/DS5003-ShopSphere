package com.shop.controller;

import com.shop.dto.AdjustStockRequest;
import com.shop.dto.InventoryTransactionResponse;
import com.shop.dto.PageResponse;
import com.shop.dto.ProductResponse;
import com.shop.dto.StockChangeRequest;
import com.shop.security.ShopUserPrincipal;
import com.shop.service.InventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Admin-only (enforced by SecurityConfig). Every change writes an inventory ledger row. */
@RestController
@RequestMapping("/api/admin/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping("/products")
    public List<ProductResponse> products() {
        return inventoryService.getInventoryProducts().stream().map(ProductResponse::from).toList();
    }

    @GetMapping
    public List<InventoryTransactionResponse> allTransactions() {
        return inventoryService.getAllTransactions();
    }

    @GetMapping("/paged")
    public PageResponse<InventoryTransactionResponse> pagedTransactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return PageResponse.from(inventoryService.getTransactionsPage(
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200))));
    }

    @GetMapping("/product/{productId}")
    public List<InventoryTransactionResponse> productHistory(@PathVariable Long productId) {
        return inventoryService.getProductHistory(productId);
    }

    @PostMapping("/stock-in")
    public ResponseEntity<InventoryTransactionResponse> stockIn(@Valid @RequestBody StockChangeRequest req,
                                                                @AuthenticationPrincipal ShopUserPrincipal admin) {
        return created(inventoryService.addStock(req.productId(), req.quantity(), req.reason(), admin.getId()));
    }

    @PostMapping("/stock-out")
    public ResponseEntity<InventoryTransactionResponse> stockOut(@Valid @RequestBody StockChangeRequest req,
                                                                 @AuthenticationPrincipal ShopUserPrincipal admin) {
        return created(inventoryService.removeStock(req.productId(), req.quantity(), req.reason(), admin.getId()));
    }

    @PostMapping("/return")
    public ResponseEntity<InventoryTransactionResponse> returnStock(@Valid @RequestBody StockChangeRequest req,
                                                                    @AuthenticationPrincipal ShopUserPrincipal admin) {
        return created(inventoryService.returnStock(req.productId(), req.quantity(), req.reason(), admin.getId()));
    }

    @PostMapping("/adjust")
    public ResponseEntity<InventoryTransactionResponse> adjust(@Valid @RequestBody AdjustStockRequest req,
                                                               @AuthenticationPrincipal ShopUserPrincipal admin) {
        return created(inventoryService.adjustStock(req.productId(), req.newQuantity(), req.reason(), admin.getId()));
    }

    private ResponseEntity<InventoryTransactionResponse> created(com.shop.model.InventoryTransaction tx) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.toResponse(tx));
    }
}
