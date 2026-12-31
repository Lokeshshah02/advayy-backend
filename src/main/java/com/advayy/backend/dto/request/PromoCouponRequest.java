package com.advayy.backend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PromoCouponRequest {
    @NotBlank(message = "Coupon code is required.")
    private String code;

    private String storeId;

    private String discountType; // FLAT | PERCENT

    @NotNull(message = "Discount value is required.")
    @DecimalMin(value = "1.0", message = "Discount value must be at least 1.")
    private Double discountValue;

    private Double minOrderAmount;

    private Boolean active;
}
