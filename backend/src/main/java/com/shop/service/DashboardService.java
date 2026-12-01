package com.shop.service;

import com.shop.dto.DashboardResponse;
import com.shop.dto.DashboardResponse.CategoryRevenue;
import com.shop.dto.DashboardResponse.DailyRevenue;
import com.shop.enums.OrderStatus;
import com.shop.enums.UserRole;
import com.shop.repository.ProductRepository;
import com.shop.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin KPIs. Revenue = DELIVERED orders only; CANCELLED orders are always excluded from every revenue figure.
 * Category revenue is derived from order_items joined to products (not from order totals).
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final DateTimeFormatter SQLITE_TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int LOW_STOCK_THRESHOLD = 5;

    private final JdbcTemplate jdbc;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderPricingService pricingService;

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(String range) {
        String normalized = normalizeRange(range);
        String since = sinceFor(normalized);
        String cutoff = since == null ? "" : " AND o.order_date >= ?";
        Object[] args = since == null ? new Object[0] : new Object[]{since};

        BigDecimal delivered = money(jdbc.queryForObject(
                "SELECT COALESCE(SUM(o.total_amount), 0) FROM orders o WHERE o.status = 'DELIVERED'" + cutoff,
                BigDecimal.class, args));
        BigDecimal booked = money(jdbc.queryForObject(
                "SELECT COALESCE(SUM(o.total_amount), 0) FROM orders o WHERE o.status <> 'CANCELLED'" + cutoff,
                BigDecimal.class, args));

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (OrderStatus s : OrderStatus.values()) {
            byStatus.put(s.name(), 0L);
        }
        jdbc.query("SELECT o.status, COUNT(*) FROM orders o WHERE 1=1" + cutoff + " GROUP BY o.status",
                rs -> {
                    byStatus.put(rs.getString(1), rs.getLong(2));
                }, args);
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();

        List<CategoryRevenue> categories = jdbc.query("""
                SELECT p.category, COALESCE(SUM(oi.price * oi.quantity), 0), COALESCE(SUM(oi.quantity), 0)
                FROM order_items oi
                JOIN orders o ON o.id = oi.order_id
                JOIN products p ON p.id = oi.product_id
                WHERE o.status <> 'CANCELLED'""" + cutoff + """
                 GROUP BY p.category ORDER BY 2 DESC""",
                (rs, i) -> new CategoryRevenue(rs.getString(1), money(rs.getBigDecimal(2)), rs.getLong(3)), args);

        List<DailyRevenue> daily = jdbc.query(
                "SELECT date(o.order_date), COALESCE(SUM(o.total_amount), 0), COUNT(*) FROM orders o "
                        + "WHERE o.status = 'DELIVERED'" + cutoff + " GROUP BY date(o.order_date) ORDER BY 1",
                (rs, i) -> new DailyRevenue(rs.getString(1), money(rs.getBigDecimal(2)), rs.getLong(3)), args);

        return new DashboardResponse(
                normalized, pricingService.getCurrency(), delivered, booked,
                total, byStatus.getOrDefault("CANCELLED", 0L), byStatus,
                userRepository.countByRole(UserRole.CUSTOMER), productRepository.count(),
                productRepository.countByQuantityLessThanEqual(LOW_STOCK_THRESHOLD),
                categories, daily);
    }

    static String normalizeRange(String range) {
        if (range == null || range.isBlank()) {
            return "30d";
        }
        String r = range.trim().toLowerCase(Locale.ROOT);
        return switch (r) {
            case "today", "7d", "30d", "90d", "365d", "all" -> r;
            default -> throw new IllegalArgumentException(
                    "range must be one of today, 7d, 30d, 90d, 365d, all");
        };
    }

    private static String sinceFor(String range) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC); // SQLite CURRENT_TIMESTAMP is UTC
        LocalDateTime since = switch (range) {
            case "today" -> now.toLocalDate().atStartOfDay();
            case "7d" -> now.minusDays(7);
            case "30d" -> now.minusDays(30);
            case "90d" -> now.minusDays(90);
            case "365d" -> now.minusDays(365);
            default -> null;
        };
        return since == null ? null : since.format(SQLITE_TS);
    }

    private static BigDecimal money(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }
}
