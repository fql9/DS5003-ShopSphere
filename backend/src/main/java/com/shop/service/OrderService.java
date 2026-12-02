package com.shop.service;

import com.shop.dto.OrderDetailsResponse;
import com.shop.dto.OrderItemResponse;
import com.shop.dto.OrderResponse;
import com.shop.dto.PlaceOrderRequest;
import com.shop.enums.OrderStatus;
import com.shop.enums.PaymentMethod;
import com.shop.enums.PaymentStatus;
import com.shop.event.OrderPlacedEvent;
import com.shop.event.OrderStatusChangedEvent;
import com.shop.exception.ConflictException;
import com.shop.exception.InsufficientStockException;
import com.shop.exception.InvalidOrderTransitionException;
import com.shop.exception.ResourceNotFoundException;
import com.shop.model.Cart;
import com.shop.model.Order;
import com.shop.model.OrderItem;
import com.shop.model.Product;
import com.shop.model.User;
import com.shop.repository.OrderItemRepository;
import com.shop.repository.OrderRepository;
import com.shop.repository.ProductRepository;
import com.shop.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartService cartService;
    private final InventoryService inventoryService;
    private final OrderPricingService pricingService;
    private final ApplicationEventPublisher events;
    private final PlatformTransactionManager transactionManager;
    private final CheckoutKeyLock checkoutKeyLock;

    // ---- checkout ----------------------------------------------------------

    /**
     * Turns the user's cart into an order. Idempotent on (userId, checkoutKey): a replay
     * returns the originally created order instead of creating (and charging stock for) another.
     */
    public OrderDetailsResponse placeOrder(Long userId, PlaceOrderRequest req) {
        String key = req.checkoutKey().trim();
        return checkoutKeyLock.withLock(userId, key, () ->
                new TransactionTemplate(transactionManager)
                        .execute(status -> placeOrderInTransaction(userId, req, key)));
    }

    /**
     * Runs while the checkout-key lock is held. The surrounding TransactionTemplate commits
     * before the lock is released, so a concurrent replay observes the stored order.
     */
    private OrderDetailsResponse placeOrderInTransaction(Long userId, PlaceOrderRequest req, String key) {
        var existing = orderRepository.findByUserIdAndCheckoutKey(userId, key);
        if (existing.isPresent()) {
            return toDetails(existing.get(), false);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));

        List<Cart> cartItems = cartService.getRawCartItems(userId);
        if (cartItems.isEmpty()) {
            throw new ConflictException("CART_EMPTY", "Your cart is empty");
        }

        // Price from the catalogue at checkout time, in a stable product order.
        List<Cart> sorted = new ArrayList<>(cartItems);
        sorted.sort(Comparator.comparing(Cart::getProductId));
        Map<Long, Product> products = productRepository
                .findAllById(sorted.stream().map(Cart::getProductId).toList())
                .stream().collect(Collectors.toMap(Product::getId, p -> p));

        BigDecimal subtotal = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();
        for (Cart c : sorted) {
            Product p = products.get(c.getProductId());
            if (p == null) {
                throw new ConflictException("PRODUCT_UNAVAILABLE", "A product in your cart is no longer available");
            }
            int available = p.getQuantity() == null ? 0 : p.getQuantity();
            if (available < c.getQuantity()) {
                throw new InsufficientStockException(p.getId(), p.getName(), available, c.getQuantity());
            }
            subtotal = subtotal.add(p.getPrice().multiply(BigDecimal.valueOf(c.getQuantity())));
            OrderItem item = new OrderItem();
            item.setProductId(p.getId());
            item.setQuantity(c.getQuantity());
            item.setPrice(p.getPrice());
            items.add(item);
        }
        OrderPricingService.Pricing pricing = pricingService.compute(subtotal);

        Order order = new Order();
        order.setUserId(userId);
        order.setSubtotal(pricing.subtotal());
        order.setShipping(pricing.shipping());
        order.setTax(pricing.tax());
        order.setTotalAmount(pricing.total());
        order.setCurrency(pricing.currency());
        order.setStatus(OrderStatus.PENDING);
        order.setShippingAddress(req.shippingAddress().trim());
        order.setPaymentMethod(req.paymentMethod());
        order.setPaymentStatus(req.paymentMethod() == PaymentMethod.COD
                ? PaymentStatus.PAYMENT_DUE : PaymentStatus.SIMULATED);
        order.setCheckoutKey(key);
        Order saved = orderRepository.saveAndFlush(order);

        for (OrderItem item : items) {
            item.setOrderId(saved.getId());
        }
        orderItemRepository.saveAll(items);
        orderItemRepository.flush();

        // Atomic guarded stock decrement + SALE ledger row. Throws (and rolls back) if stock raced away.
        for (OrderItem item : items) {
            inventoryService.recordSale(saved.getId(), item.getProductId(), item.getQuantity(), userId);
        }

        cartService.clearCart(userId);

        events.publishEvent(new OrderPlacedEvent(saved.getId(), userId, user.getName(), user.getEmail(),
                saved.getTotalAmount(), saved.getCurrency()));

        Order reloaded = orderRepository.findById(saved.getId()).orElse(saved);
        return toDetails(reloaded, false);
    }

    // ---- status machine ----------------------------------------------------

    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus next, Long actorUserId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
        OrderStatus current = order.getStatus();

        if (current == next) {
            return toResponse(order, true); // idempotent no-op (e.g. double-clicked cancel)
        }
        if (!current.canTransitionTo(next)) {
            throw new InvalidOrderTransitionException(current, next);
        }
        if (orderRepository.updateStatusIfCurrent(orderId, current, next) == 0) {
            throw new ConflictException("ORDER_STATE_CHANGED",
                    "Order status was changed by another request; reload and retry");
        }

        if (next == OrderStatus.CANCELLED) {
            for (OrderItem item : orderItemRepository.findByOrderIdOrderByIdAsc(orderId)) {
                inventoryService.recordReturn(orderId, item.getProductId(), item.getQuantity(), actorUserId);
            }
        }
        if (next == OrderStatus.DELIVERED) {
            // Cash on delivery is collected at delivery time.
            orderRepository.updatePaymentStatusIfCurrent(orderId, PaymentStatus.PAYMENT_DUE, PaymentStatus.PAID);
        }

        Order updated = orderRepository.findById(orderId).orElseThrow();
        userRepository.findById(updated.getUserId()).ifPresent(u ->
                events.publishEvent(new OrderStatusChangedEvent(orderId, u.getId(), u.getName(), u.getEmail(),
                        current, next)));
        return toResponse(updated, true);
    }

    // ---- reads -------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<OrderResponse> getByUserId(Long userId) {
        return orderRepository.findByUserIdOrderByOrderDateDescIdDesc(userId).stream()
                .map(OrderResponse::from).toList();
    }

    /** Customer view; orders owned by someone else are reported as not found. */
    @Transactional(readOnly = true)
    public OrderDetailsResponse getOrderDetails(Long orderId, Long userId) {
        Order order = orderRepository.findById(orderId)
                .filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
        return toDetails(order, false);
    }

    @Transactional(readOnly = true)
    public OrderDetailsResponse getAdminOrderDetails(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
        return toDetails(order, true);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return withCustomers(orderRepository.findAllByOrderByOrderDateDescIdDesc());
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersPage(OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "orderDate", "id"));
        Page<Order> result = status == null ? orderRepository.findAll(pageable)
                : orderRepository.findByStatus(status, pageable);
        List<OrderResponse> content = withCustomers(result.getContent());
        return new org.springframework.data.domain.PageImpl<>(content, pageable, result.getTotalElements());
    }

    // ---- mapping -----------------------------------------------------------

    private OrderDetailsResponse toDetails(Order order, boolean includeCustomer) {
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(order.getId());
        Map<Long, Product> products = productRepository
                .findAllById(items.stream().map(OrderItem::getProductId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Product::getId, p -> p));
        List<OrderItemResponse> itemResponses = items.stream().map(i -> {
            Product p = products.get(i.getProductId());
            return new OrderItemResponse(i.getId(), i.getOrderId(), i.getProductId(),
                    p == null ? null : p.getName(), p == null ? null : p.getImageUrl(),
                    i.getQuantity(), i.getPrice(), i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity())));
        }).toList();
        return new OrderDetailsResponse(toResponse(order, includeCustomer), itemResponses);
    }

    private OrderResponse toResponse(Order order, boolean includeCustomer) {
        if (!includeCustomer) {
            return OrderResponse.from(order);
        }
        return withCustomers(List.of(order)).get(0);
    }

    private List<OrderResponse> withCustomers(Collection<Order> orders) {
        Set<Long> userIds = orders.stream().map(Order::getUserId).collect(Collectors.toSet());
        Map<Long, User> users = new HashMap<>();
        userRepository.findAllById(userIds).forEach(u -> users.put(u.getId(), u));
        return orders.stream().map(o -> {
            User u = users.get(o.getUserId());
            return OrderResponse.from(o, u == null ? null : u.getName(), u == null ? null : u.getEmail());
        }).toList();
    }
}
