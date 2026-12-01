package com.shop.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Admin KPIs for a time range.
 * <ul>
 *   <li>deliveredRevenue: sum of total_amount of DELIVERED orders (cancelled orders never count)</li>
 *   <li>bookedRevenue: sum of total_amount for all non-cancelled orders</li>
 *   <li>categoryRevenue: sum(order_items.price * quantity) per product category, non-cancelled orders</li>
 * </ul>
 */
public record DashboardResponse(
        String range,
        String currency,
        BigDecimal deliveredRevenue,
        BigDecimal bookedRevenue,
        long totalOrders,
        long cancelledOrders,
        Map<String, Long> ordersByStatus,
        long totalCustomers,
        long totalProducts,
        long lowStockProducts,
        List<CategoryRevenue> categoryRevenue,
        List<DailyRevenue> dailyRevenue
) {
    public record CategoryRevenue(String category, BigDecimal revenue, long unitsSold) {
    }

    public record DailyRevenue(String date, BigDecimal revenue, long orders) {
    }
}
