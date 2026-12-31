package com.advayy.backend.dto.request;

import lombok.Data;

@Data
public class AdminProductUpdateRequest {
    private Double price;
    private Double discountPrice;
    private Integer stock;
    private Boolean available;
}
