package com.shop;

import com.fasterxml.jackson.databind.JsonNode;
import com.shop.TestSupport.Auth;
import com.shop.dto.InventoryTransactionResponse;
import com.shop.enums.InventoryTransactionType;
import com.shop.enums.UserRole;
import com.shop.model.User;
import com.shop.repository.ProductRepository;
import com.shop.repository.UserRepository;
import com.shop.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.shop.TestSupport.PASSWORD;
import static com.shop.TestSupport.json;
import static com.shop.TestSupport.login;
import static com.shop.TestSupport.read;
import static com.shop.TestSupport.register;
import static com.shop.TestSupport.uniqueEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end order lifecycle through the HTTP API (session + CSRF) against a real SQLite file. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderFlowIT {

    private static final long PRODUCT_ID = 1L; // seeded by V2 (AeroBeat Wireless Earbuds)

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired InventoryService inventory;
    @Autowired PasswordEncoder encoder;

    private Auth newCustomer() throws Exception {
        String email = uniqueEmail("cust");
        register(mvc, "Order Customer", email, PASSWORD);
        return login(mvc, email, PASSWORD);
    }

    private Auth newAdmin() throws Exception {
        User admin = new User();
        admin.setName("Test Admin");
        admin.setEmail(uniqueEmail("admin"));
        admin.setPassword(encoder.encode(PASSWORD));
        admin.setRole(UserRole.ADMIN);
        users.saveAndFlush(admin);
        return login(mvc, admin.getEmail(), PASSWORD);
    }

    private void addToCart(Auth auth, long productId, int qty) throws Exception {
        mvc.perform(auth.withCsrf(post("/api/cart")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("productId", productId, "quantity", qty))))
                .andExpect(status().isCreated());
    }

    private JsonNode placeOrder(Auth auth, String checkoutKey) throws Exception {
        return read(mvc.perform(auth.withCsrf(post("/api/orders")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("shippingAddress", "1 Test Street, Hong Kong",
                                "paymentMethod", "CARD", "checkoutKey", checkoutKey))))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private int stock() {
        return products.findQuantityById(PRODUCT_ID).orElseThrow();
    }

    @Test
    void placeOrderPricesFromCatalogueAndWritesSaleLedger() throws Exception {
        Auth customer = newCustomer();
        int before = stock();
        addToCart(customer, PRODUCT_ID, 2);

        mvc.perform(customer.withSession(get("/api/cart/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(5998.00));

        JsonNode created = placeOrder(customer, "chk-" + System.nanoTime());
        JsonNode order = created.get("order");
        assertThat(order.get("status").asText()).isEqualTo("PENDING");
        assertThat(order.get("subtotal").decimalValue()).isEqualByComparingTo("5998.00");
        // subtotal 5998 >= 2000 free-shipping threshold, 5% tax.
        assertThat(order.get("shipping").decimalValue()).isEqualByComparingTo("0");
        assertThat(order.get("tax").decimalValue()).isEqualByComparingTo("299.90");
        assertThat(order.get("totalAmount").decimalValue()).isEqualByComparingTo("6297.90");
        assertThat(created.get("items")).hasSize(1);

        assertThat(stock()).isEqualTo(before - 2);
        List<InventoryTransactionResponse> ledger = inventory.getProductHistory(PRODUCT_ID);
        assertThat(ledger.get(0).type()).isEqualTo(InventoryTransactionType.SALE);
        assertThat(ledger.get(0).newQuantity()).isEqualTo(before - 2);
        assertThat(ledger.get(0).orderId()).isEqualTo(order.get("id").asLong());

        // Cart was emptied by checkout.
        mvc.perform(customer.withSession(get("/api/cart"))).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void replayingTheSameCheckoutKeyReturnsTheOriginalOrderWithoutSecondCharge() throws Exception {
        Auth customer = newCustomer();
        int before = stock();
        addToCart(customer, PRODUCT_ID, 1);

        String key = "idem-" + System.nanoTime();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService requests = Executors.newFixedThreadPool(2);
        Future<Long> first;
        Future<Long> second;
        try {
            first = requests.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return placeOrder(customer, key).get("order").get("id").asLong();
            });
            second = requests.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return placeOrder(customer, key).get("order").get("id").asLong();
            });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            long firstId = first.get(10, TimeUnit.SECONDS);
            long secondId = second.get(10, TimeUnit.SECONDS);
            assertThat(secondId).isEqualTo(firstId);
        } finally {
            start.countDown();
            requests.shutdownNow();
        }

        assertThat(stock()).isEqualTo(before - 1);
        long sales = inventory.getProductHistory(PRODUCT_ID).stream()
                .filter(t -> t.type() == InventoryTransactionType.SALE).count();
        assertThat(sales).isEqualTo(1);
        mvc.perform(customer.withSession(get("/api/orders")))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void cancelRestoresStockAndWritesReturnLedgerRow() throws Exception {
        Auth customer = newCustomer();
        Auth admin = newAdmin();
        int before = stock();
        addToCart(customer, PRODUCT_ID, 3);
        long orderId = placeOrder(customer, "cancel-" + System.nanoTime()).get("order").get("id").asLong();
        assertThat(stock()).isEqualTo(before - 3);

        mvc.perform(admin.withCsrf(patch("/api/admin/orders/{id}/status", orderId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(stock()).isEqualTo(before);
        List<InventoryTransactionResponse> ledger = inventory.getProductHistory(PRODUCT_ID);
        assertThat(ledger.get(0).type()).isEqualTo(InventoryTransactionType.RETURN);
        assertThat(ledger.get(0).quantity()).isEqualTo(3);
        assertThat(ledger.get(0).orderId()).isEqualTo(orderId);

        // Cancelling again is an idempotent no-op: no second RETURN row, stock unchanged.
        mvc.perform(admin.withCsrf(patch("/api/admin/orders/{id}/status", orderId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk());
        assertThat(stock()).isEqualTo(before);
        assertThat(inventory.getProductHistory(PRODUCT_ID).stream()
                .filter(t -> t.type() == InventoryTransactionType.RETURN)).hasSize(1);
    }

    @Test
    void invalidTransitionReturns409() throws Exception {
        Auth customer = newCustomer();
        Auth admin = newAdmin();
        addToCart(customer, PRODUCT_ID, 1);
        long orderId = placeOrder(customer, "bad-" + System.nanoTime()).get("order").get("id").asLong();

        // PENDING -> DELIVERED skips CONFIRMED/SHIPPED.
        mvc.perform(admin.withCsrf(patch("/api/admin/orders/{id}/status", orderId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "DELIVERED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_ORDER_TRANSITION"));

        // CANCELLED is terminal.
        mvc.perform(admin.withCsrf(patch("/api/admin/orders/{id}/status", orderId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "CANCELLED"))))
                .andExpect(status().isOk());
        mvc.perform(admin.withCsrf(patch("/api/admin/orders/{id}/status", orderId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_ORDER_TRANSITION"));
    }

    @Test
    void emptyCartAndInsufficientStockAreConflicts() throws Exception {
        Auth customer = newCustomer();
        mvc.perform(customer.withCsrf(post("/api/orders")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("shippingAddress", "1 Test Street",
                                "paymentMethod", "COD"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.checkoutKey").exists());

        mvc.perform(customer.withCsrf(post("/api/orders")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("shippingAddress", "1 Test Street",
                                "paymentMethod", "COD", "checkoutKey", "empty-" + System.nanoTime()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CART_EMPTY"));

        mvc.perform(customer.withCsrf(post("/api/cart")).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("productId", PRODUCT_ID, "quantity", stock() + 1))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }

    @Test
    void customersCannotReadEachOthersOrders() throws Exception {
        Auth owner = newCustomer();
        Auth other = newCustomer();
        addToCart(owner, PRODUCT_ID, 1);
        long orderId = placeOrder(owner, "own-" + System.nanoTime()).get("order").get("id").asLong();
        mvc.perform(other.withSession(get("/api/orders/{id}", orderId))).andExpect(status().isNotFound());
        mvc.perform(owner.withSession(get("/api/orders/{id}", orderId))).andExpect(status().isOk());
    }
}
