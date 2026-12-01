package com.shop.controller;

import com.shop.dto.DashboardResponse;
import com.shop.dto.OrderDetailsResponse;
import com.shop.dto.OrderResponse;
import com.shop.dto.PageResponse;
import com.shop.dto.UpdateOrderStatusRequest;
import com.shop.dto.UpdateUserStatusRequest;
import com.shop.dto.UserResponse;
import com.shop.enums.OrderStatus;
import com.shop.security.ShopUserPrincipal;
import com.shop.service.DashboardService;
import com.shop.service.OrderService;
import com.shop.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** All routes require ROLE_ADMIN (enforced in SecurityConfig for /api/admin/**). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final OrderService orderService;
    private final DashboardService dashboardService;

    @GetMapping("/users")
    public List<UserResponse> listUsers() {
        return userService.listAll();
    }

    @PatchMapping("/users/{id}/status")
    public UserResponse updateUserStatus(@PathVariable Long id,
                                         @Valid @RequestBody UpdateUserStatusRequest req,
                                         @AuthenticationPrincipal ShopUserPrincipal admin) {
        return userService.updateStatus(id, req.status(), admin.getId());
    }

    @GetMapping("/orders")
    public List<OrderResponse> listOrders() {
        return orderService.getAllOrders();
    }

    @GetMapping("/orders/paged")
    public PageResponse<OrderResponse> listOrdersPaged(@RequestParam(required = false) OrderStatus status,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return PageResponse.from(orderService.getOrdersPage(status, page, size));
    }

    @GetMapping("/orders/{id}")
    public OrderDetailsResponse orderDetails(@PathVariable Long id) {
        return orderService.getAdminOrderDetails(id);
    }

    @PatchMapping("/orders/{id}/status")
    public OrderResponse updateOrderStatus(@PathVariable Long id,
                                           @Valid @RequestBody UpdateOrderStatusRequest req,
                                           @AuthenticationPrincipal ShopUserPrincipal admin) {
        return orderService.updateStatus(id, req.status(), admin.getId());
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestParam(required = false) String range) {
        return dashboardService.getDashboard(range);
    }
}
