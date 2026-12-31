package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexed;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "stores")
public class Store {
    @Id
    private String id;

    @Indexed
    private String managerId;

    private String name;

    private String description;

    private String image;

    private List<String> images;

    private Address address;

    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
    private GeoJsonPoint location;

    private List<String> categories;

    private Double rating;

    private Integer totalReviews;

    private Boolean isOpen;

    private Instant pausedUntil;

    private String openingTime;

    private String closingTime;

    private Double deliveryRadius; // in km

    private Boolean verified;
}
