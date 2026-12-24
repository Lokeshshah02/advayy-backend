package com.advayy.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductSearchResponse {
    private String productId;
    private String productName;
    private String productDescription;
    private Double price;
    private Double discountPrice;
    private Double rating;
    private String image;
    private String unit;
    private Double unitQuantity;
    private Integer stock;
    private Boolean isAvailable;
    
    // Store metadata
    private String storeId;
    private String storeName;
    private Double storeDistance; // in km
    private Double storeLatitude;
    private Double storeLongitude;
    private Boolean storeIsOpen;
}
