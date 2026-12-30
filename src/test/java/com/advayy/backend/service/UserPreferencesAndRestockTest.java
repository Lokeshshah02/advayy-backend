package com.advayy.backend.service;

import com.advayy.backend.dto.request.ProductRequest;
import com.advayy.backend.dto.response.UserPreferencesResponse;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.NotificationType;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.CategoryRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserPreferencesAndRestockTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StoreService storeService;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private UserPreferencesService userPreferencesService;

    @InjectMocks
    private ProductService productService;

    @Test
    void addsAndRemovesFavoriteStores() {
        User user = User.builder().id("u1").build();
        when(storeService.getStoreById("s1")).thenReturn(Store.builder().id("s1").build());
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserPreferencesResponse added = userPreferencesService.addFavoriteStore("u1", "s1");
        assertEquals(List.of("s1"), added.getFavoriteStoreIds());

        UserPreferencesResponse removed = userPreferencesService.removeFavoriteStore("u1", "s1");
        assertTrue(removed.getFavoriteStoreIds().isEmpty());
    }

    @Test
    void notifiesWatchlistUsersWhenOutOfStockProductIsRestocked() {
        Product existing = Product.builder()
                .id("p1")
                .storeId("s1")
                .name("Fresh Bread")
                .price(40.0)
                .stock(0)
                .isAvailable(false)
                .categoryId("c1")
                .build();
        User watcher = User.builder()
                .id("u1")
                .watchlistProductIds(List.of("p1"))
                .build();
        when(productRepository.findById("p1")).thenReturn(Optional.of(existing));
        when(storeService.getStoreById("s1")).thenReturn(
                Store.builder().id("s1").managerId("m1").build()
        );
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findByWatchlistProductIdsContaining("p1")).thenReturn(List.of(watcher));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductRequest request = new ProductRequest();
        request.setStoreId("s1");
        request.setName("Fresh Bread");
        request.setPrice(40.0);
        request.setCategoryId("c1");
        request.setStock(10);
        request.setIsAvailable(true);

        productService.updateProduct("p1", request, "m1");

        verify(notificationService).sendNotification(
                eq("u1"),
                eq(NotificationType.PRODUCT_RESTOCKED),
                eq("Back in stock!"),
                eq("Fresh Bread is back in stock."),
                any()
        );
        assertTrue(watcher.getWatchlistProductIds().isEmpty());
    }

    @Test
    void savesAndDeletesLabeledAddressesWithDeliveryNotes() {
        User user = User.builder().id("u1").build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        Address address = Address.builder()
                .label("Work")
                .line1("MG Road 42")
                .city("Bengaluru")
                .state("Karnataka")
                .pincode("560001")
                .deliveryNote("Leave at reception")
                .build();

        List<Address> saved = userPreferencesService.saveAddress("u1", address);
        assertEquals(1, saved.size());
        assertEquals("Work", saved.get(0).getLabel());
        assertEquals("India", saved.get(0).getCountry());
        assertEquals("Leave at reception", saved.get(0).getDeliveryNote());

        List<Address> afterDelete = userPreferencesService.deleteSavedAddress("u1", saved.get(0).getId());
        assertTrue(afterDelete.isEmpty());
    }
}
