package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "products")
public class Product {
    @Id
    private String id;

    @Indexed
    private String storeId;

    private String name;

    private String description;

    private Double price;

    private Double discountPrice;

    private Double rating;

    private String image;

    @Indexed
    private String categoryId;

    private List<String> tags;

    private Integer stock;

    private Double unitQuantity;

    private Boolean isAvailable;

    private String unit; // e.g. "kg", "piece", "litre"
}
