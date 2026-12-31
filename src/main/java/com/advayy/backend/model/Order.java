package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "orders")
public class Order {
    @Id
    private String id;

    @Indexed
    private String userId;

    @Indexed
    private String storeId;

    private String storeName;

    private List<OrderItem> items;

    private Double subtotal;

    private Double deliveryFee;

    private Double total;

    private OrderStatus status;

    private PaymentMethod paymentMethod;

    private PaymentStatus paymentStatus;

    private String cancelledBy;

    private boolean reviewed;

    private Integer customerRating;

    private boolean selfPickup;

    private String pickupCode;

    private String deliveryCode;

    private Double storeLatitude;

    private Double storeLongitude;

    @Indexed
    private String deliveryPartnerId;

    private String deliveryPartnerName;

    private Double driverLatitude;

    private Double driverLongitude;

    private Instant driverLocationUpdatedAt;

    private Address deliveryAddress;

    private String deliverySlot;

    private String substitutionPreference;

    private String substitutionNote;

    private String couponCode;

    private Double discountAmount;

    private Double walletAmountUsed;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
