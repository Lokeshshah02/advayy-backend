package com.advayy.backend.service;

import com.advayy.backend.dto.request.BatchProductRequest;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductBatchTemplateTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StoreService storeService;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void createsBatchStarterProductsForOwnedStore() {
        when(storeService.getStoreById("s1"))
                .thenReturn(Store.builder().id("s1").managerId("m1").build());
        when(productRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        ProductRequest item = new ProductRequest();
        item.setStoreId("s1");
        item.setName("Toor Dal");
        item.setPrice(140.0);
        item.setCategoryId("cat-1");
        item.setStock(20);
        item.setUnit("kg");
        item.setUnitQuantity(1.0);

        BatchProductRequest batch = new BatchProductRequest();
        batch.setStoreId("s1");
        batch.setItems(List.of(item));

        List<Product> saved = productService.createBatchProducts(batch, "m1");
        assertEquals(1, saved.size());
        assertEquals("Toor Dal", saved.get(0).getName());
        verify(productRepository).saveAll(anyList());
    }

    @Test
    void rejectsBatchProductsForAnotherManagersStore() {
        when(storeService.getStoreById("s1"))
                .thenReturn(Store.builder().id("s1").managerId("other").build());

        BatchProductRequest batch = new BatchProductRequest();
        batch.setStoreId("s1");
        batch.setItems(List.of());

        assertThrows(
                SecurityException.class,
                () -> productService.createBatchProducts(batch, "m1")
        );
    }
}
