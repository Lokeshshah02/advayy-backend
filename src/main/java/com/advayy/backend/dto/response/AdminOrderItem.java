package com.advayy.backend.dto.response;

import com.advayy.backend.model.OrderItem;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.PaymentStatus;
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
public class AdminOrderItem {
    private String id;
    private String userId;
    private String customerName;
    private String customerEmail;
    private String storeId;
    private String storeName;
    private List<OrderItem> items;
    private Double subtotal;
    private Double deliveryFee;
    private Double total;
    private OrderStatus status;
    private String outcomeCategory; // PENDING | SUCCESS | FAILURE
    private PaymentMethod paymentMethod;
    private PaymentStatus paymentStatus;
    private String cancelledBy;
    private boolean selfPickup;
    private String deliverySlot;
    private String substitutionPreference;
    private String substitutionNote;
    private String couponCode;
    private Double discountAmount;
    private Double walletAmountUsed;
    private String deliveryPartnerId;
    private String deliveryPartnerName;
    private Instant createdAt;
    private Instant updatedAt;
}
