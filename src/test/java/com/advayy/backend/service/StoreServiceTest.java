package com.advayy.backend.service;

import com.advayy.backend.dto.request.StoreRequest;
import com.advayy.backend.dto.response.ManagerAnalyticsResponse;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderItem;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.Store;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.StoreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StoreServiceTest {

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private StoreService storeService;

    @Test
    void createsMultipleStoresForTheSameManager() {
        StoreRequest request = new StoreRequest();
        request.setName("Market");
        request.setLine1("1 Main Street");
        request.setCity("Bengaluru");
        request.setState("Karnataka");
        request.setPincode("560001");
        request.setLatitude(12.9716);
        request.setLongitude(77.5946);
        request.setDeliveryRadius(5.0);
        when(storeRepository.save(any(Store.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Store first = storeService.createStore(request, "manager-1");
        Store second = storeService.createStore(request, "manager-1");

        assertNotNull(first);
        assertNotNull(second);
        assertEquals("India", first.getAddress().getCountry());
        verify(storeRepository, times(2)).save(any(Store.class));
    }

    @Test
    void persistsMultipleDistinctStoreImagesAndSetsPrimaryImage() {
        StoreRequest request = new StoreRequest();
        request.setName("Photo Market");
        request.setLine1("1 Main Street");
        request.setCity("Bengaluru");
        request.setState("Karnataka");
        request.setPincode("560001");
        request.setLatitude(12.9716);
        request.setLongitude(77.5946);
        request.setDeliveryRadius(5.0);
        request.setImages(List.of(
                "http://10.0.2.2:8080/api/files/507f1f77bcf86cd799439011",
                "http://10.0.2.2:8080/api/files/507f1f77bcf86cd799439012",
                "http://10.0.2.2:8080/api/files/507f1f77bcf86cd799439011"
        ));
        when(storeRepository.save(any(Store.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Store created = storeService.createStore(request, "manager-1");

        assertEquals(2, created.getImages().size());
        assertEquals("http://10.0.2.2:8080/api/files/507f1f77bcf86cd799439011", created.getImage());
    }

    @Test
    void rejectsUnsafeStoreImageUrls() {
        StoreRequest request = new StoreRequest();
        request.setName("Bad Image Market");
        request.setLine1("1 Main Street");
        request.setCity("Bengaluru");
        request.setState("Karnataka");
        request.setPincode("560001");
        request.setLatitude(12.9716);
        request.setLongitude(77.5946);
        request.setDeliveryRadius(5.0);
        request.setImages(List.of("javascript:alert(1)"));

        assertThrows(IllegalArgumentException.class, () -> storeService.createStore(request, "manager-1"));
    }

    @Test
    void computesManagerAnalyticsAcrossOwnedStores() {
        Store openStore = Store.builder().id("s1").name("Store One").isOpen(true).rating(4.8).build();
        Store closedStore = Store.builder().id("s2").name("Store Two").isOpen(false).rating(4.5).build();
        when(storeRepository.findAllByManagerId("manager-1")).thenReturn(List.of(openStore, closedStore));

        when(productRepository.findByStoreIdIn(List.of("s1", "s2"))).thenReturn(List.of(
                Product.builder().id("p1").storeId("s1").stock(20).isAvailable(true).build(),
                Product.builder().id("p2").storeId("s1").stock(3).isAvailable(true).build(),
                Product.builder().id("p3").storeId("s2").stock(0).isAvailable(false).build()
        ));

        when(orderRepository.findByStoreIdIn(List.of("s1", "s2"))).thenReturn(List.of(
                Order.builder().id("o1").storeId("s1").status(OrderStatus.PLACED).total(250.0).build(),
                Order.builder().id("o2").storeId("s1").status(OrderStatus.DELIVERED).total(150.0).build(),
                Order.builder().id("o3").storeId("s2").status(OrderStatus.CANCELLED).total(999.0).build()
        ));

        ManagerAnalyticsResponse analytics = storeService.getManagerAnalytics("manager-1");

        assertEquals(2, analytics.getTotalStores());
        assertEquals(1, analytics.getOpenStores());
        assertEquals(3, analytics.getTotalProducts());
        assertEquals(2, analytics.getLowStockProducts());
        assertEquals(3, analytics.getTotalOrders());
        assertEquals(1, analytics.getActiveOrders());
        assertEquals(1, analytics.getCompletedOrders());
        assertEquals(400.0, analytics.getTotalRevenue());
        assertEquals(2, analytics.getStores().size());
        assertEquals(400.0, analytics.getStores().get(0).getRevenue());
    }

    @Test
    void pausesAndResumesStoreForTemporaryBreak() {
        Store openStore = Store.builder().id("s1").managerId("manager-1").isOpen(true).build();
        when(storeRepository.findById("s1")).thenReturn(Optional.of(openStore));
        when(storeRepository.save(any(Store.class))).thenAnswer(inv -> inv.getArgument(0));

        Store paused = storeService.pauseStore("s1", 30, "manager-1");
        assertNotNull(paused.getPausedUntil());
        assertFalse(storeService.isStoreEffectivelyOpen(paused));

        Store resumed = storeService.pauseStore("s1", 0, "manager-1");
        assertNull(resumed.getPausedUntil());
        assertTrue(storeService.isStoreEffectivelyOpen(resumed));
    }

    @Test
    void filtersAnalyticsByTimeframeAndRanksTopProducts() {
        Store openStore = Store.builder().id("s1").name("Store One").isOpen(true).build();
        when(storeRepository.findAllByManagerId("manager-1")).thenReturn(List.of(openStore));
        when(productRepository.findByStoreIdIn(List.of("s1"))).thenReturn(List.of());
        Instant now = Instant.now();
        Order recent = Order.builder()
                .id("o-new")
                .storeId("s1")
                .status(OrderStatus.DELIVERED)
                .total(180.0)
                .createdAt(now.minus(Duration.ofDays(2)))
                .items(List.of(
                        OrderItem.builder().productId("p1").productName("Milk").quantity(3).total(180.0).build()
                ))
                .build();
        Order old = Order.builder()
                .id("o-old")
                .storeId("s1")
                .status(OrderStatus.DELIVERED)
                .total(500.0)
                .createdAt(now.minus(Duration.ofDays(14)))
                .items(List.of(
                        OrderItem.builder().productId("p2").productName("Rice").quantity(5).total(500.0).build()
                ))
                .build();
        when(orderRepository.findByStoreIdIn(List.of("s1"))).thenReturn(List.of(recent, old));

        ManagerAnalyticsResponse last7Days = storeService.getManagerAnalytics("manager-1", 7);

        assertEquals(1, last7Days.getTotalOrders());
        assertEquals(180.0, last7Days.getTotalRevenue());
        assertEquals(1, last7Days.getTopProducts().size());
        assertEquals("Milk", last7Days.getTopProducts().get(0).getProductName());
        assertEquals(3, last7Days.getTopProducts().get(0).getUnitsSold());
    }

    @Test
    void deletesStoreOnlyWhenNoActiveOrdersRemain() {
        Store store = Store.builder().id("s1").managerId("manager-1").build();
        when(storeRepository.findById("s1")).thenReturn(Optional.of(store));
        when(orderRepository.findByStoreIdOrderByCreatedAtDesc("s1")).thenReturn(List.of(
                Order.builder().id("o-active").status(OrderStatus.CONFIRMED).build()
        ));

        assertThrows(IllegalStateException.class, () -> storeService.deleteStore("s1", "manager-1"));

        when(orderRepository.findByStoreIdOrderByCreatedAtDesc("s1")).thenReturn(List.of(
                Order.builder().id("o-done").status(OrderStatus.DELIVERED).build()
        ));
        when(productRepository.findByStoreId("s1")).thenReturn(List.of());

        storeService.deleteStore("s1", "manager-1");
        verify(storeRepository).delete(store);
    }

    @Test
    void fallsBackToHaversineDistanceWhenGeoNearIndexIsMissing() {
        when(storeRepository.findByLocationNear(any(Point.class), any(Distance.class)))
                .thenThrow(new InvalidDataAccessApiUsageException(
                        "Command failed with error 291 (NoQueryExecutionPlans): error processing query: ns=advayy.stores"));

        Store closest = Store.builder()
                .id("s-near")
                .name("Close Store")
                .location(new GeoJsonPoint(77.6790, 12.9280))
                .build();
        Store mid = Store.builder()
                .id("s-mid")
                .name("Mid Store")
                .location(new GeoJsonPoint(77.6900, 12.9350))
                .build();
        Store far = Store.builder()
                .id("s-far")
                .name("Far Store")
                .location(new GeoJsonPoint(77.9500, 13.2000))
                .build();
        Store missingLoc = Store.builder()
                .id("s-noloc")
                .name("No Location")
                .build();

        when(storeRepository.findAll()).thenReturn(List.of(far, mid, missingLoc, closest));

        List<Store> results = storeService.getNearbyStores(12.9279, 77.6781, 5.0);

        assertEquals(2, results.size());
        assertEquals("s-near", results.get(0).getId());
        assertEquals("s-mid", results.get(1).getId());
    }
}
