package com.advayy.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminProductItem {
    private String id;
    private String storeId;
    private String storeName;
    private String categoryId;
    private String categoryName;
    private String name;
    private String description;
    private Double price;
    private Double discountPrice;
    private Double rating;
    private String image;
    private List<String> tags;
    private Integer stock;
    private Double unitQuantity;
    private String unit;
    private boolean available;
}
