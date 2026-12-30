package com.advayy.backend.dto.response;

import com.advayy.backend.model.Address;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryResponse {
    private String id;
    private String orderId;
    private String storeId;
    private String storeName;
    private Double pickupLatitude;
    private Double pickupLongitude;
    private Double deliveryLatitude;
    private Double deliveryLongitude;
    private Address pickupAddress;
    private Address deliveryAddress;
    private String customerName;
    private String customerPhone;
    private String deliveryPartnerName;
    private Integer itemCount;
    private Double estimatedDistance;
    private Double estimatedEarning;
    private String status;
    private Instant assignedAt;
    private Instant deliveredAt;
    private Double driverLatitude;
    private Double driverLongitude;
    private Instant driverLocationUpdatedAt;
}
