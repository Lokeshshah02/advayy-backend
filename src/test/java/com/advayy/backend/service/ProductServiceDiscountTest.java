package com.advayy.backend.service;

import com.advayy.backend.dto.request.ProductRequest;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.Store;
import com.advayy.backend.repository.CategoryRepository;
import com.advayy.backend.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceDiscountTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StoreService storeService;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void rejectsOfferPriceNotLowerThanRegularPrice() {
        when(storeService.getStoreById("store-1")).thenReturn(
                Store.builder().id("store-1").managerId("manager-1").build()
        );

        ProductRequest request = new ProductRequest();
        request.setStoreId("store-1");
        request.setName("Milk");
        request.setCategoryId("cat-1");
        request.setPrice(60.0);
        request.setDiscountPrice(60.0);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(request, "manager-1")
        );

        assertEquals(
                "Offer price must be zero or greater and lower than regular price.",
                error.getMessage()
        );
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void persistsValidOfferPrice() {
        when(storeService.getStoreById("store-1")).thenReturn(
                Store.builder().id("store-1").managerId("manager-1").build()
        );
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductRequest request = new ProductRequest();
        request.setStoreId("store-1");
        request.setName("Milk");
        request.setCategoryId("cat-1");
        request.setPrice(60.0);
        request.setDiscountPrice(48.0);

        Product saved = productService.createProduct(request, "manager-1");
        assertEquals(48.0, saved.getDiscountPrice());
    }
}
