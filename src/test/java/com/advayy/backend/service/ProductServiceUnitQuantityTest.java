package com.advayy.backend.service;

import com.advayy.backend.dto.request.ProductRequest;
import com.advayy.backend.dto.response.ProductSearchResponse;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.Store;
import com.advayy.backend.repository.CategoryRepository;
import com.advayy.backend.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;

import java.util.List;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceUnitQuantityTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private StoreService storeService;

    @InjectMocks
    private ProductService productService;

    @Test
    void returnsLegacyProductsWithOneUnitAndUnchangedStock() {
        Store store = Store.builder()
                .id("store-1")
                .name("Market")
                .location(new GeoJsonPoint(77.5946, 12.9716))
                .build();
        Product legacyProduct = Product.builder()
                .id("product-1")
                .storeId("store-1")
                .unit("kg")
                .stock(20)
                .build();
        when(storeService.getNearbyStores(12.9716, 77.5946, 5.0)).thenReturn(List.of(store));
        when(productRepository.searchProductsInStores(List.of("store-1"), "apple"))
                .thenReturn(List.of(legacyProduct));

        List<ProductSearchResponse> results =
                productService.searchProductsNearby("apple", 12.9716, 77.5946, 5.0);

        assertEquals(1.0, results.get(0).getUnitQuantity());
        assertEquals(20, results.get(0).getStock());
    }

    @Test
    void createsProductWithPackAmountSeparateFromStockCount() {
        ProductRequest request = new ProductRequest();
        request.setStoreId("store-1");
        request.setName("Apples");
        request.setPrice(120.0);
        request.setUnit("kg");
        request.setUnitQuantity(0.5);
        request.setStock(20);
        Store store = Store.builder().id("store-1").managerId("manager-1").build();
        when(storeService.getStoreById("store-1")).thenReturn(store);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product created = productService.createProduct(request, "manager-1");

        assertEquals(0.5, created.getUnitQuantity());
        assertEquals(20, created.getStock());
    }

    @Test
    void defaultsPackAmountToOneForLegacyCompatibleRequests() {
        ProductRequest request = new ProductRequest();
        request.setStoreId("store-1");
        request.setName("Egg");
        request.setPrice(10.0);
        Store store = Store.builder().id("store-1").managerId("manager-1").build();
        when(storeService.getStoreById("store-1")).thenReturn(store);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product created = productService.createProduct(request, "manager-1");

        assertEquals(1.0, created.getUnitQuantity());
    }

    @Test
    void escapesRegexSpecialCharactersAndSkipsBlankQueries() {
        Store store = Store.builder()
                .id("store-1")
                .name("Market")
                .location(new GeoJsonPoint(77.5946, 12.9716))
                .build();
        when(storeService.getNearbyStores(12.9716, 77.5946, 5.0)).thenReturn(List.of(store));
        when(productRepository.searchProductsInStores(List.of("store-1"), "milk \\(1L\\) \\+ bread"))
                .thenReturn(List.of());

        assertEquals(0, productService.searchProductsNearby("   ", 12.9716, 77.5946, 5.0).size());
        assertEquals(0, productService.searchProductsNearby("milk (1L) + bread", 12.9716, 77.5946, 5.0).size());
    }
}
