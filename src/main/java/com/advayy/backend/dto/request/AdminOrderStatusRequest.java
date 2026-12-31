package com.advayy.backend.dto.request;

import com.advayy.backend.model.OrderStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminOrderStatusRequest {
    @NotNull(message = "Order status is required")
    private OrderStatus status;
    private String note;
}
