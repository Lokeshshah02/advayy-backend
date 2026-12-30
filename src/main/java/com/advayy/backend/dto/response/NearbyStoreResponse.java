package com.advayy.backend.dto.response;

import com.advayy.backend.model.Address;
import com.advayy.backend.model.Store;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NearbyStoreResponse {
    private String id;
    private String name;
    private String description;
    private String image;
    private List<String> images;
    private Address address;
    private List<String> categories;
    private Double latitude;
    private Double longitude;
    private Double rating;
    private Boolean isOpen;
    private String openingTime;
    private String closingTime;
    private Double deliveryRadius;

    public static NearbyStoreResponse from(Store store) {
        List<String> images = store.getImages();
        if (images == null || images.isEmpty()) {
            images = store.getImage() == null ? List.of() : List.of(store.getImage());
        }

        return NearbyStoreResponse.builder()
                .id(store.getId())
                .name(store.getName())
                .description(store.getDescription())
                .image(store.getImage())
                .images(images)
                .address(store.getAddress())
                .categories(store.getCategories() == null ? List.of() : store.getCategories())
                .latitude(store.getLocation().getY())
                .longitude(store.getLocation().getX())
                .rating(store.getRating())
                .isOpen(store.getIsOpen())
                .openingTime(store.getOpeningTime())
                .closingTime(store.getClosingTime())
                .deliveryRadius(store.getDeliveryRadius())
                .build();
    }
}
