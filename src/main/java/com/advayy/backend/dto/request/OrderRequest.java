package com.advayy.backend.dto.request;

import com.advayy.backend.model.Address;
import com.advayy.backend.model.PaymentMethod;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class OrderRequest {
    @NotBlank(message = "Store ID is required")
    private String storeId;

    @NotEmpty(message = "Cart items cannot be empty")
    private List<OrderItemRequest> items;

    private Address deliveryAddress;

    private boolean selfPickup;

    private PaymentMethod paymentMethod;

    private String deliverySlot;

    private String substitutionPreference;

    private String couponCode;

    private boolean useWalletCredit;

    @Data
    public static class OrderItemRequest {
        @NotBlank(message = "Product ID is required")
        private String productId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        private Integer quantity;
    }
}
