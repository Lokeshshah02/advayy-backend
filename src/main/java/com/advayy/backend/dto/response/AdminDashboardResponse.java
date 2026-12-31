package com.advayy.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminDashboardResponse {
    // Users & Retention
    private long totalUsers;
    private long customerCount;
    private long storeManagerCount;
    private long deliveryPartnerCount;
    private long adminCount;
    private long deletedProfilesCount;

    // Stores & Inventory
    private long totalStores;
    private long openStores;
    private long pausedStores;
    private long totalProducts;
    private long availableProducts;
    private long lowStockProducts;
    private long outOfStockProducts;
    private long discountedProducts;

    // Orders & Outcomes
    private long totalOrders;
    private long pendingOrders;
    private long completedOrders;
    private long failedOrders;
    private long selfPickupOrders;
    private long deliveryOrders;

    // Revenue & Unit Economics
    private double grossGmv;
    private double completedRevenue;
    private double failedOrderValue;
    private double averageOrderValue;
    private double totalDeliveryFees;
    private double completionRatePercent;
    private double failureRatePercent;

    // Fleet, Hourly Shifts & Support
    private long totalDeliveries;
    private long completedDeliveries;
    private long rejectedDeliveries;
    private long totalRiderBookings;
    private long requestedRiderBookings;
    private long activeRiderBookings;
    private long completedRiderBookings;
    private long cancelledRiderBookings;
    private long totalBookedRiderHours;
    private double riderBookingRevenue;
    private double averageOrdersPerBookedHour;
    private long openComplaints;
    private long inReviewComplaints;
    private long resolvedComplaints;

    // Charts & Leaderboards
    private Map<String, Long> ordersByStatus;
    private Map<String, Long> paymentMethodBreakdown;
    private Map<String, Long> paymentStatusBreakdown;
    private Map<String, Long> bookingDurationBreakdown;
    private List<DailyMetricPoint> dailyTrend;
    private List<StoreSummaryItem> topStores;
    private List<LowStockProductItem> lowStockAlerts;
    private List<CategoryInsight> categoryInsights;
    private List<DriverPerformanceItem> driverPerformance;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DailyMetricPoint {
        private String date;
        private long orders;
        private long completedOrders;
        private long failedOrders;
        private double revenue;
        private long newUsers;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class StoreSummaryItem {
        private String storeId;
        private String name;
        private String city;
        private boolean open;
        private Double rating;
        private long totalOrders;
        private double revenue;
        private long productCount;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LowStockProductItem {
        private String productId;
        private String name;
        private String storeId;
        private String storeName;
        private int stock;
        private Double price;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CategoryInsight {
        private String categoryId;
        private String categoryName;
        private long productCount;
        private long outOfStockCount;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DriverPerformanceItem {
        private String driverId;
        private String driverName;
        private long completedDeliveries;
        private long activeDeliveries;
        private long rejectedDeliveries;
        private double totalEarnings;
    }
}
