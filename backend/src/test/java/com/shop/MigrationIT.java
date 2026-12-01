package com.shop;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The context only starts if Flyway can apply V1 + V2 to a fresh SQLite file. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MigrationIT {

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void flywayAppliedBothMigrations() {
        assertThat(flyway.info().applied()).hasSize(2);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("2");
        Integer failed = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0", Integer.class);
        assertThat(failed).isZero();
    }

    @Test
    void coreTablesAndIndexesExist() {
        List<String> tables = jdbc.queryForList(
                "SELECT name FROM sqlite_master WHERE type='table'", String.class);
        assertThat(tables).contains("users", "products", "cart", "orders", "order_items",
                "inventory_transactions");
        List<String> indexes = jdbc.queryForList(
                "SELECT name FROM sqlite_master WHERE type='index'", String.class);
        assertThat(indexes).contains("idx_products_category", "idx_orders_user_date",
                "uq_inventory_sale_return");
    }

    @Test
    void seedProductsHaveMatchingOpeningBalanceLedger() {
        Integer products = jdbc.queryForObject("SELECT COUNT(*) FROM products", Integer.class);
        assertThat(products).isGreaterThanOrEqualTo(12);
        Integer mismatched = jdbc.queryForObject("""
                SELECT COUNT(*) FROM products p
                WHERE p.quantity <> COALESCE((SELECT it.new_quantity FROM inventory_transactions it
                                              WHERE it.product_id = p.id ORDER BY it.id DESC LIMIT 1), 0)
                """, Integer.class);
        assertThat(mismatched).isZero();
    }

    @Test
    void checkConstraintsAreEnforced() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO products(name, category, price, mrp, quantity)
                VALUES ('Bad', 'Toys', 10, 10, 1)"""))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO products(name, category, price, mrp, quantity)
                VALUES ('Negative stock', 'Home', 10, 10, -1)"""))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void foreignKeysAreEnforcedOnThePooledConnection() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO cart(user_id, product_id, quantity) VALUES (999999, 1, 1)"))
                .isInstanceOf(DataAccessException.class);
    }
}
