package com.advayy.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class BatchProductRequest {
    @NotBlank(message = "Store ID is required")
    private String storeId;

    @NotEmpty(message = "At least one product item is required")
    @Valid
    private List<ProductRequest> items;
}
