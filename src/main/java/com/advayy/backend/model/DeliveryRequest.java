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
@Document(collection = "delivery_requests")
public class DeliveryRequest {
    @Id
    private String id;

    @Indexed
    private String orderId;

    private String storeId;

    private String storeName;

    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
    private GeoJsonPoint pickupLocation;

    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
    private GeoJsonPoint deliveryLocation;

    private Address pickupAddress;

    private Address deliveryAddress;

    private String customerName;

    private String customerPhone;

    private Integer itemCount;

    private Double estimatedDistance; // in km

    private Double estimatedEarning; // in ₹

    private DeliveryStatus status;

    @Indexed
    private String deliveryPartnerId;

    private String deliveryPartnerName;

    private List<String> rejectedDriverIds;

    private Instant assignedAt;

    private Instant deliveredAt;

    private Double driverLatitude;

    private Double driverLongitude;

    private Instant driverLocationUpdatedAt;
}
