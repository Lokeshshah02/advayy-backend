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
public class AdminStoreItem {
    private String id;
    private String name;
    private String description;
    private String managerId;
    private String managerName;
    private String managerEmail;
    private Address address;
    private List<String> categories;
    private Double rating;
    private Integer totalReviews;
    private boolean open;
    private boolean effectivelyOpen;
    private boolean verified;
    private Instant pausedUntil;
    private Double deliveryRadius;
    private long productCount;
    private long totalOrders;
    private double revenue;
}
