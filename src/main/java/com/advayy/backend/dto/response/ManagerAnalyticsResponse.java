package com.advayy.backend.dto.response;

import com.advayy.backend.model.Address;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ManagerAnalyticsResponse {
    private int totalStores;
    private int openStores;
    private int totalProducts;
    private int lowStockProducts;
    private int totalOrders;
    private int activeOrders;
    private int completedOrders;
    private double totalRevenue;
    private List<StoreAnalyticsItem> stores;
    private List<TopProductItem> topProducts;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TopProductItem {
        private String productId;
        private String productName;
        private int unitsSold;
        private double revenue;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class StoreAnalyticsItem {
        private String id;
        private String name;
        private String description;
        private String image;
        private List<String> images;
        private Address address;
        private Boolean isOpen;
        private Instant pausedUntil;
        private Double rating;
        private int productCount;
        private int lowStockCount;
        private int orderCount;
        private int activeOrderCount;
        private double revenue;
    }
}
