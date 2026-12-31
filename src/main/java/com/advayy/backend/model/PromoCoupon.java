package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "promo_coupons")
public class PromoCoupon {
    @Id
    private String id;

    @Indexed(unique = true)
    private String code;

    private String storeId; // Optional: null means valid across all stores

    private String storeName;

    @Builder.Default
    private String discountType = "FLAT"; // FLAT | PERCENT

    private Double discountValue;

    @Builder.Default
    private Double minOrderAmount = 0.0;

    @Builder.Default
    private Boolean active = true;

    private String createdBy;

    @CreatedDate
    private Instant createdAt;

    private Instant expiresAt;
}
