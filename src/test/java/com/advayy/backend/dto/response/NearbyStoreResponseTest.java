package com.advayy.backend.dto.response;

import com.advayy.backend.model.Store;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NearbyStoreResponseTest {

    @Test
    void fallsBackToLegacyImageAndPreservesCoordinateOrder() {
        String image = "https://example.invalid/store.jpg";
        Store store = Store.builder()
                .id("store-1")
                .image(image)
                .categories(List.of("cat-1", "cat-2"))
                .location(new GeoJsonPoint(77.6, 12.9))
                .build();

        NearbyStoreResponse response = NearbyStoreResponse.from(store);

        assertEquals(List.of(image), response.getImages());
        assertEquals(List.of("cat-1", "cat-2"), response.getCategories());
        assertEquals(12.9, response.getLatitude());
        assertEquals(77.6, response.getLongitude());
    }
}
