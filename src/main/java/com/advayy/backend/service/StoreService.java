package com.advayy.backend.service;

import com.advayy.backend.config.MongoIndexConfig;
import com.advayy.backend.dto.request.StoreRequest;
import com.advayy.backend.dto.response.ManagerAnalyticsResponse;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderItem;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.Store;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.util.GeoUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class StoreService {
    private static final int LOW_STOCK_THRESHOLD = 5;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired(required = false)
    private MongoTemplate mongoTemplate;

    public List<Store> getNearbyStores(Double latitude, Double longitude, Double radiusInKm) {
        if (latitude == null || longitude == null || !Double.isFinite(latitude) || !Double.isFinite(longitude)) {
            throw new IllegalArgumentException("Valid latitude and longitude are required.");
        }
        double effectiveRadiusKm = (radiusInKm != null && Double.isFinite(radiusInKm) && radiusInKm > 0)
                ? radiusInKm
                : 5.0;

        // GeoJSON coordinate order: (longitude, latitude)
        Point point = new Point(longitude, latitude);
        Distance distance = new Distance(effectiveRadiusKm, Metrics.KILOMETERS);
        try {
            return storeRepository.findByLocationNear(point, distance);
        } catch (DataAccessException ex) {
            log.warn("Geospatial store lookup failed ({}); attempting index recovery and fallback.", ex.getMessage());
            try {
                if (mongoTemplate != null) {
                    MongoIndexConfig.ensureStoreLocationIndex(mongoTemplate);
                    return storeRepository.findByLocationNear(point, distance);
                }
            } catch (DataAccessException retryEx) {
                log.warn("Retry after creating 2dsphere index failed ({}); using Haversine fallback.", retryEx.getMessage());
            }
            return findNearbyStoresFallback(latitude, longitude, effectiveRadiusKm);
        }
    }

    private List<Store> findNearbyStoresFallback(double latitude, double longitude, double radiusInKm) {
        return storeRepository.findAll().stream()
                .filter(store -> store.getLocation() != null
                        && GeoUtils.calculateDistanceKm(
                                latitude,
                                longitude,
                                store.getLocation().getY(),
                                store.getLocation().getX()
                        ) <= radiusInKm)
                .sorted(Comparator.comparingDouble(store -> GeoUtils.calculateDistanceKm(
                        latitude,
                        longitude,
                        store.getLocation().getY(),
                        store.getLocation().getX()
                )))
                .collect(Collectors.toList());
    }

    public Store getStoreById(String id) {
        return storeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Store not found with ID: " + id));
    }

    public Optional<Store> getStoreByManagerId(String managerId) {
        return storeRepository.findByManagerId(managerId);
    }

    public List<Store> getStoresByManagerId(String managerId) {
        return storeRepository.findAllByManagerId(managerId);
    }

    public Store createStore(StoreRequest request, String managerId) {
        GeoJsonPoint geoPoint = new GeoJsonPoint(request.getLongitude(), request.getLatitude());
        List<String> resolvedImages = resolveStoreImages(request);
        String primaryImage = resolvedImages.isEmpty() ? null : resolvedImages.get(0);

        Address address = buildAddress(request);

        Store store = Store.builder()
                .managerId(managerId)
                .name(request.getName())
                .description(request.getDescription())
                .image(primaryImage)
                .images(resolvedImages)
                .address(address)
                .location(geoPoint)
                .categories(request.getCategories())
                .rating(5.0) // Default rating
                .isOpen(true)
                .openingTime(request.getOpeningTime() != null ? request.getOpeningTime() : "08:00 AM")
                .closingTime(request.getClosingTime() != null ? request.getClosingTime() : "10:00 PM")
                .deliveryRadius(request.getDeliveryRadius())
                .build();

        return storeRepository.save(store);
    }

    public Store updateStore(String id, StoreRequest request, String managerId) {
        Store store = getStoreById(id);
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }

        store.setName(request.getName());
        store.setDescription(request.getDescription());
        if (request.getImage() != null || request.getImages() != null) {
            List<String> resolvedImages = resolveStoreImages(request);
            store.setImages(resolvedImages);
            store.setImage(resolvedImages.isEmpty() ? null : resolvedImages.get(0));
        }

        store.setAddress(buildAddress(request));

        GeoJsonPoint geoPoint = new GeoJsonPoint(request.getLongitude(), request.getLatitude());
        store.setLocation(geoPoint);

        if (request.getCategories() != null) {
            store.setCategories(request.getCategories());
        }
        if (request.getOpeningTime() != null) {
            store.setOpeningTime(request.getOpeningTime());
        }
        if (request.getClosingTime() != null) {
            store.setClosingTime(request.getClosingTime());
        }
        store.setDeliveryRadius(request.getDeliveryRadius());

        return storeRepository.save(store);
    }

    public Store toggleStoreStatus(String id, String managerId) {
        Store store = getStoreById(id);
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }
        store.setIsOpen(!Boolean.TRUE.equals(store.getIsOpen()));
        if (Boolean.TRUE.equals(store.getIsOpen())) {
            store.setPausedUntil(null);
        }
        return storeRepository.save(store);
    }

    public Store pauseStore(String id, int minutes, String managerId) {
        Store store = getStoreById(id);
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }
        if (minutes <= 0) {
            store.setPausedUntil(null);
        } else {
            store.setPausedUntil(Instant.now().plus(Duration.ofMinutes(minutes)));
        }
        return storeRepository.save(store);
    }

    public void deleteStore(String id, String managerId) {
        Store store = getStoreById(id);
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }
        List<Order> storeOrders = orderRepository.findByStoreIdOrderByCreatedAtDesc(id);
        boolean hasActiveOrders = storeOrders.stream().anyMatch(order ->
                order.getStatus() != OrderStatus.DELIVERED && order.getStatus() != OrderStatus.CANCELLED
        );
        if (hasActiveOrders) {
            throw new IllegalStateException("Complete or cancel active orders before deleting this store.");
        }
        List<Product> products = productRepository.findByStoreId(id);
        if (!products.isEmpty()) {
            productRepository.deleteAll(products);
        }
        storeRepository.delete(store);
    }

    public boolean isStoreEffectivelyOpen(Store store) {
        if (!Boolean.TRUE.equals(store.getIsOpen())) {
            return false;
        }
        return store.getPausedUntil() == null || !store.getPausedUntil().isAfter(Instant.now());
    }

    public ManagerAnalyticsResponse getManagerAnalytics(String managerId) {
        return getManagerAnalytics(managerId, 0);
    }

    public ManagerAnalyticsResponse getManagerAnalytics(String managerId, int days) {
        List<Store> stores = storeRepository.findAllByManagerId(managerId);
        if (stores.isEmpty()) {
            return ManagerAnalyticsResponse.builder()
                    .totalStores(0)
                    .openStores(0)
                    .totalProducts(0)
                    .lowStockProducts(0)
                    .totalOrders(0)
                    .activeOrders(0)
                    .completedOrders(0)
                    .totalRevenue(0.0)
                    .stores(List.of())
                    .topProducts(List.of())
                    .build();
        }

        Instant cutoff = days > 0 ? Instant.now().minus(Duration.ofDays(days)) : null;
        List<String> storeIds = stores.stream().map(Store::getId).toList();
        Map<String, List<Product>> productsByStore = productRepository.findByStoreIdIn(storeIds)
                .stream()
                .collect(Collectors.groupingBy(Product::getStoreId));
        Map<String, List<Order>> ordersByStore = orderRepository.findByStoreIdIn(storeIds)
                .stream()
                .filter(order -> cutoff == null
                        || (order.getCreatedAt() != null && !order.getCreatedAt().isBefore(cutoff)))
                .collect(Collectors.groupingBy(Order::getStoreId));

        int openStores = 0;
        int totalProducts = 0;
        int lowStockProducts = 0;
        int totalOrders = 0;
        int activeOrders = 0;
        int completedOrders = 0;
        double totalRevenue = 0.0;

        List<ManagerAnalyticsResponse.StoreAnalyticsItem> storeItems = new ArrayList<>();
        for (Store store : stores) {
            boolean isPaused = store.getPausedUntil() != null
                    && store.getPausedUntil().isAfter(Instant.now());
            boolean isOpen = isStoreEffectivelyOpen(store);
            if (isOpen) {
                openStores++;
            }

            List<Product> storeProducts = productsByStore.getOrDefault(store.getId(), List.of());
            int storeLowStock = (int) storeProducts.stream()
                    .filter(p -> !Boolean.TRUE.equals(p.getIsAvailable())
                            || p.getStock() == null
                            || p.getStock() <= LOW_STOCK_THRESHOLD)
                    .count();

            List<Order> storeOrders = ordersByStore.getOrDefault(store.getId(), List.of());
            int storeActiveOrders = (int) storeOrders.stream()
                    .filter(o -> o.getStatus() != OrderStatus.DELIVERED && o.getStatus() != OrderStatus.CANCELLED)
                    .count();
            int storeCompletedOrders = (int) storeOrders.stream()
                    .filter(o -> o.getStatus() == OrderStatus.DELIVERED)
                    .count();
            double storeRevenue = storeOrders.stream()
                    .filter(o -> o.getStatus() != OrderStatus.CANCELLED && o.getTotal() != null)
                    .mapToDouble(Order::getTotal)
                    .sum();

            totalProducts += storeProducts.size();
            lowStockProducts += storeLowStock;
            totalOrders += storeOrders.size();
            activeOrders += storeActiveOrders;
            completedOrders += storeCompletedOrders;
            totalRevenue += storeRevenue;

            List<String> images = store.getImages();
            if ((images == null || images.isEmpty()) && store.getImage() != null && !store.getImage().isBlank()) {
                images = List.of(store.getImage());
            }

            storeItems.add(ManagerAnalyticsResponse.StoreAnalyticsItem.builder()
                    .id(store.getId())
                    .name(store.getName())
                    .description(store.getDescription())
                    .image(store.getImage())
                    .images(images != null ? images : List.of())
                    .address(store.getAddress())
                    .isOpen(isOpen)
                    .pausedUntil(isPaused ? store.getPausedUntil() : null)
                    .rating(store.getRating())
                    .productCount(storeProducts.size())
                    .lowStockCount(storeLowStock)
                    .orderCount(storeOrders.size())
                    .activeOrderCount(storeActiveOrders)
                    .revenue(Math.round(storeRevenue * 100.0) / 100.0)
                    .build());
        }

        Map<String, ManagerAnalyticsResponse.TopProductItem> topProductMap = new LinkedHashMap<>();
        for (List<Order> storeOrderList : ordersByStore.values()) {
            for (Order order : storeOrderList) {
                if (order.getStatus() == OrderStatus.CANCELLED || order.getItems() == null) {
                    continue;
                }
                for (OrderItem item : order.getItems()) {
                    if (item.getProductId() == null) {
                        continue;
                    }
                    ManagerAnalyticsResponse.TopProductItem existing = topProductMap.get(item.getProductId());
                    int qty = item.getQuantity() != null ? item.getQuantity() : 0;
                    double lineTotal = item.getTotal() != null ? item.getTotal() : 0.0;
                    if (existing == null) {
                        topProductMap.put(
                                item.getProductId(),
                                ManagerAnalyticsResponse.TopProductItem.builder()
                                        .productId(item.getProductId())
                                        .productName(item.getProductName())
                                        .unitsSold(qty)
                                        .revenue(Math.round(lineTotal * 100.0) / 100.0)
                                        .build()
                        );
                    } else {
                        existing.setUnitsSold(existing.getUnitsSold() + qty);
                        existing.setRevenue(
                                Math.round((existing.getRevenue() + lineTotal) * 100.0) / 100.0
                        );
                    }
                }
            }
        }
        List<ManagerAnalyticsResponse.TopProductItem> topProducts = topProductMap.values().stream()
                .sorted(Comparator.comparingInt(ManagerAnalyticsResponse.TopProductItem::getUnitsSold)
                        .reversed()
                        .thenComparing(Comparator.comparingDouble(
                                ManagerAnalyticsResponse.TopProductItem::getRevenue).reversed()))
                .limit(5)
                .toList();

        return ManagerAnalyticsResponse.builder()
                .totalStores(stores.size())
                .openStores(openStores)
                .totalProducts(totalProducts)
                .lowStockProducts(lowStockProducts)
                .totalOrders(totalOrders)
                .activeOrders(activeOrders)
                .completedOrders(completedOrders)
                .totalRevenue(Math.round(totalRevenue * 100.0) / 100.0)
                .stores(storeItems)
                .topProducts(topProducts)
                .build();
    }

    private Address buildAddress(StoreRequest request) {
        String country = request.getCountry() != null && !request.getCountry().isBlank()
                ? request.getCountry().trim()
                : "India";
        return Address.builder()
                .line1(request.getLine1())
                .line2(request.getLine2())
                .city(request.getCity())
                .state(request.getState())
                .country(country)
                .pincode(request.getPincode())
                .build();
    }

    private List<String> resolveStoreImages(StoreRequest request) {
        Set<String> resolved = new LinkedHashSet<>();
        if (request.getImage() != null && !request.getImage().isBlank()) {
            String trimmed = request.getImage().trim();
            validateImageUrl(trimmed);
            resolved.add(trimmed);
        }
        if (request.getImages() != null) {
            for (String imageUrl : request.getImages()) {
                if (imageUrl != null && !imageUrl.isBlank()) {
                    String trimmed = imageUrl.trim();
                    validateImageUrl(trimmed);
                    resolved.add(trimmed);
                }
            }
        }
        return new ArrayList<>(resolved);
    }

    private void validateImageUrl(String imageUrl) {
        if (imageUrl.startsWith("/api/files/")) {
            return;
        }
        try {
            URI uri = URI.create(imageUrl);
            String scheme = uri.getScheme();
            if (uri.getHost() != null && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                return;
            }
        } catch (IllegalArgumentException ignored) {
            // Handled below
        }
        throw new IllegalArgumentException("Store image must be a valid image URL.");
    }
}
