package com.shop;

import com.shop.dto.InventoryTransactionResponse;
import com.shop.enums.InventoryTransactionType;
import com.shop.exception.InsufficientStockException;
import com.shop.model.InventoryTransaction;
import com.shop.repository.ProductRepository;
import com.shop.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InventoryServiceIT {

    private static final long PRODUCT_ID = 2L; // seeded by V2

    @Autowired InventoryService inventory;
    @Autowired ProductRepository products;

    private int stock() {
        return products.findQuantityById(PRODUCT_ID).orElseThrow();
    }

    @Test
    void stockInAndOutMoveQuantityAndWriteLedgerRows() {
        int start = stock();

        InventoryTransaction in = inventory.addStock(PRODUCT_ID, 10, "Supplier delivery", null);
        assertThat(in.getType()).isEqualTo(InventoryTransactionType.STOCK_IN);
        assertThat(in.getPreviousQuantity()).isEqualTo(start);
        assertThat(in.getNewQuantity()).isEqualTo(start + 10);
        assertThat(stock()).isEqualTo(start + 10);

        InventoryTransaction out = inventory.removeStock(PRODUCT_ID, 4, "Damaged", null);
        assertThat(out.getType()).isEqualTo(InventoryTransactionType.STOCK_OUT);
        assertThat(out.getPreviousQuantity()).isEqualTo(start + 10);
        assertThat(out.getNewQuantity()).isEqualTo(start + 6);
        assertThat(stock()).isEqualTo(start + 6);
    }

    @Test
    void ledgerLastRowAlwaysMatchesProductQuantity() {
        inventory.addStock(PRODUCT_ID, 5, "a", null);
        inventory.removeStock(PRODUCT_ID, 2, "b", null);
        inventory.returnStock(PRODUCT_ID, 1, "c", null);
        List<InventoryTransactionResponse> history = inventory.getProductHistory(PRODUCT_ID);
        assertThat(history.get(0).newQuantity()).isEqualTo(stock());
        // Every row is internally consistent: previous +/- quantity == new (ADJUSTMENT excluded).
        for (InventoryTransactionResponse t : history) {
            if (t.type() == InventoryTransactionType.ADJUSTMENT) {
                continue;
            }
            boolean inbound = t.type() == InventoryTransactionType.STOCK_IN
                    || t.type() == InventoryTransactionType.RETURN
                    || t.type() == InventoryTransactionType.OPENING_BALANCE;
            int expected = inbound ? t.previousQuantity() + t.quantity() : t.previousQuantity() - t.quantity();
            assertThat(t.newQuantity()).isEqualTo(expected);
        }
    }

    @Test
    void stockOutBeyondAvailableIsRejectedAndLeavesStockUntouched() {
        int start = stock();
        int ledgerRows = inventory.getProductHistory(PRODUCT_ID).size();
        assertThatThrownBy(() -> inventory.removeStock(PRODUCT_ID, start + 1, "too much", null))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(stock()).isEqualTo(start);
        assertThat(inventory.getProductHistory(PRODUCT_ID)).hasSize(ledgerRows);
    }

    @Test
    void nonPositiveQuantitiesAreRejected() {
        assertThatThrownBy(() -> inventory.addStock(PRODUCT_ID, 0, "zero", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> inventory.removeStock(PRODUCT_ID, -3, "negative", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void adjustingToTheCurrentQuantityIsRejectedAsNoOp() {
        int start = stock();
        int ledgerRows = inventory.getProductHistory(PRODUCT_ID).size();
        assertThatThrownBy(() -> inventory.adjustStock(PRODUCT_ID, start, "recount", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no-op");
        assertThat(inventory.getProductHistory(PRODUCT_ID)).hasSize(ledgerRows);
    }

    @Test
    void adjustingToADifferentQuantityWritesAdjustmentRow() {
        int start = stock();
        InventoryTransaction tx = inventory.adjustStock(PRODUCT_ID, start + 7, "Cycle count", null);
        assertThat(tx.getType()).isEqualTo(InventoryTransactionType.ADJUSTMENT);
        assertThat(tx.getQuantity()).isEqualTo(7);
        assertThat(tx.getNewQuantity()).isEqualTo(start + 7);
        assertThat(stock()).isEqualTo(start + 7);

        assertThatThrownBy(() -> inventory.adjustStock(PRODUCT_ID, -1, "negative", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
