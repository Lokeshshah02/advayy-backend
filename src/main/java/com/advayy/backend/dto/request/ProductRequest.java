package com.advayy.backend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class ProductRequest {
    @NotBlank(message = "Store ID is required")
    private String storeId;

    @NotBlank(message = "Product name is required")
    private String name;

    private String description;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.0", message = "Price cannot be negative")
    private Double price;

    @DecimalMin(value = "0.0", inclusive = false, message = "Unit quantity must be greater than zero")
    private Double unitQuantity;

    private Double discountPrice;
    private String image;

    @NotBlank(message = "Category ID is required")
    private String categoryId;

    private List<String> tags;
    private Integer stock;
    private Boolean isAvailable;
    private String unit;
}
