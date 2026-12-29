package com.advayy.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class StoreRequest {
    @NotBlank(message = "Store name is required")
    private String name;

    private String description;
    private String image;
    private List<String> images;

    @NotBlank(message = "Address line 1 is required")
    private String line1;
    private String line2;
    @NotBlank(message = "City is required")
    private String city;
    @NotBlank(message = "State is required")
    private String state;
    private String country;
    @NotBlank(message = "Pincode is required")
    private String pincode;

    @NotNull(message = "Latitude is required")
    private Double latitude;
    @NotNull(message = "Longitude is required")
    private Double longitude;

    private List<String> categories;
    private String openingTime;
    private String closingTime;

    @NotNull(message = "Delivery radius is required")
    private Double deliveryRadius;
}
