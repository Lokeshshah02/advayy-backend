package com.advayy.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SubstituteOrderItemRequest {
    @NotBlank(message = "Product ID to remove or replace is required.")
    private String removeProductId;

    private String replacementProductId;

    private Integer replacementQuantity;

    private String note;
}
