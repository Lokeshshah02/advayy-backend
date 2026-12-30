package com.advayy.backend.service;

import com.advayy.backend.dto.request.BatchProductRequest;
import com.advayy.backend.dto.request.ProductRequest;
import com.advayy.backend.dto.response.ProductSearchResponse;
import com.advayy.backend.model.Category;
import com.advayy.backend.model.NotificationType;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.CategoryRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private StoreService storeService;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private NotificationService notificationService;

    public List<Product> getProductsByStoreId(String storeId) {
        return productRepository.findByStoreId(storeId);
    }

    public List<Product> getProductsByStoreIdAndCategoryId(String storeId, String categoryId) {
        return productRepository.findByStoreIdAndCategoryId(storeId, categoryId);
    }

    public List<ProductSearchResponse> searchProductsNearby(String query, Double latitude, Double longitude, Double radiusInKm) {
        String trimmedQuery = query == null ? "" : query.trim();
        if (trimmedQuery.isEmpty()) {
            return new ArrayList<>();
        }

        // 1. Fetch stores within radius
        List<Store> nearbyStores = storeService.getNearbyStores(latitude, longitude, radiusInKm);
        if (nearbyStores.isEmpty()) {
            return new ArrayList<>();
        }

        // Map stores by their ID for fast lookup
        Map<String, Store> storeMap = nearbyStores.stream()
                .collect(Collectors.toMap(Store::getId, s -> s));

        List<String> storeIds = new ArrayList<>(storeMap.keySet());

        // 2. Query products in these stores using escaped literal regex
        List<Product> products = productRepository.searchProductsInStores(storeIds, escapeRegex(trimmedQuery));

        // 3. Construct search response and compute distances
        List<ProductSearchResponse> responses = products.stream().map(product -> {
            Store store = storeMap.get(product.getStoreId());
            
            double distance = calculateDistance(
                    latitude, longitude, 
                    store.getLocation().getY(), store.getLocation().getX() // GeoJSON Point is (longitude, latitude) -> (X, Y)
            );

            return ProductSearchResponse.builder()
                    .productId(product.getId())
                    .productName(product.getName())
                    .productDescription(product.getDescription())
                    .price(product.getPrice())
                    .discountPrice(product.getDiscountPrice())
                    .rating(product.getRating())
                    .image(product.getImage())
                    .unit(product.getUnit())
                    .unitQuantity(product.getUnitQuantity() != null ? product.getUnitQuantity() : 1.0)
                    .stock(product.getStock())
                    .isAvailable(product.getIsAvailable())
                    .storeId(store.getId())
                    .storeName(store.getName())
                    .storeDistance(Math.round(distance * 100.0) / 100.0) // Round to 2 decimals
                    .storeLatitude(store.getLocation().getY())
                    .storeLongitude(store.getLocation().getX())
                    .storeIsOpen(store.getIsOpen())
                    .build();
        }).collect(Collectors.toList());

        // 4. Sort results by proximity
        responses.sort(Comparator.comparing(ProductSearchResponse::getStoreDistance));

        return responses;
    }

    public Product createProduct(ProductRequest request, String managerId) {
        Store store = storeService.getStoreById(request.getStoreId());
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }
        validateDiscountPrice(request.getPrice(), request.getDiscountPrice());

        Product product = Product.builder()
                .storeId(request.getStoreId())
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .discountPrice(request.getDiscountPrice())
                .image(request.getImage())
                .categoryId(request.getCategoryId())
                .tags(request.getTags() != null ? request.getTags() : new ArrayList<>())
                .stock(request.getStock() != null ? request.getStock() : 10)
                .unitQuantity(request.getUnitQuantity() != null ? request.getUnitQuantity() : 1.0)
                .isAvailable(request.getIsAvailable() != null ? request.getIsAvailable() : true)
                .unit(request.getUnit() != null ? request.getUnit() : "piece")
                .build();

        return productRepository.save(product);
    }

    public List<Product> createBatchProducts(BatchProductRequest request, String managerId) {
        Store store = storeService.getStoreById(request.getStoreId());
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }
        List<Product> toSave = new ArrayList<>();
        for (ProductRequest item : request.getItems()) {
            validateDiscountPrice(item.getPrice(), item.getDiscountPrice());
            toSave.add(Product.builder()
                    .storeId(request.getStoreId())
                    .name(item.getName())
                    .description(item.getDescription())
                    .price(item.getPrice())
                    .discountPrice(item.getDiscountPrice())
                    .image(item.getImage())
                    .categoryId(item.getCategoryId())
                    .tags(item.getTags() != null ? item.getTags() : new ArrayList<>())
                    .stock(item.getStock() != null ? item.getStock() : 10)
                    .unitQuantity(item.getUnitQuantity() != null ? item.getUnitQuantity() : 1.0)
                    .isAvailable(item.getIsAvailable() != null ? item.getIsAvailable() : true)
                    .unit(item.getUnit() != null ? item.getUnit() : "piece")
                    .build());
        }
        return productRepository.saveAll(toSave);
    }

    public Product updateProduct(String id, ProductRequest request, String managerId) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + id));

        Store store = storeService.getStoreById(product.getStoreId());
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }
        validateDiscountPrice(request.getPrice(), request.getDiscountPrice());
        boolean wasOrderable = isOrderable(product);

        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setDiscountPrice(request.getDiscountPrice());
        if (request.getImage() != null) {
            product.setImage(request.getImage());
        }
        product.setCategoryId(request.getCategoryId());
        if (request.getTags() != null) {
            product.setTags(request.getTags());
        }
        if (request.getStock() != null) {
            product.setStock(request.getStock());
        }
        if (request.getUnitQuantity() != null) {
            product.setUnitQuantity(request.getUnitQuantity());
        }
        if (request.getIsAvailable() != null) {
            product.setIsAvailable(request.getIsAvailable());
        }
        if (request.getUnit() != null) {
            product.setUnit(request.getUnit());
        }

        Product saved = productRepository.save(product);
        notifyRestockWatchersIfNeeded(wasOrderable, saved);
        return saved;
    }

    public void deleteProduct(String id, String managerId) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + id));

        Store store = storeService.getStoreById(product.getStoreId());
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }

        productRepository.delete(product);
    }

    public Product toggleProductAvailability(String id, String managerId) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + id));

        Store store = storeService.getStoreById(product.getStoreId());
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }

        boolean wasOrderable = isOrderable(product);
        product.setIsAvailable(!Boolean.TRUE.equals(product.getIsAvailable()));
        Product saved = productRepository.save(product);
        notifyRestockWatchersIfNeeded(wasOrderable, saved);
        return saved;
    }

    private boolean isOrderable(Product product) {
        return Boolean.TRUE.equals(product.getIsAvailable())
                && product.getStock() != null
                && product.getStock() > 0;
    }

    private void notifyRestockWatchersIfNeeded(boolean wasOrderable, Product saved) {
        if (wasOrderable || !isOrderable(saved) || userRepository == null || notificationService == null) {
            return;
        }
        List<User> watchers = userRepository.findByWatchlistProductIdsContaining(saved.getId());
        if (watchers == null || watchers.isEmpty()) {
            return;
        }
        for (User watcher : watchers) {
            Map<String, Object> data = new HashMap<>();
            data.put("productId", saved.getId());
            data.put("storeId", saved.getStoreId());
            notificationService.sendNotification(
                    watcher.getId(),
                    NotificationType.PRODUCT_RESTOCKED,
                    "Back in stock!",
                    saved.getName() + " is back in stock.",
                    data
            );
            List<String> updatedWatchlist = watcher.getWatchlistProductIds() == null
                    ? new ArrayList<>()
                    : new ArrayList<>(watcher.getWatchlistProductIds());
            updatedWatchlist.remove(saved.getId());
            watcher.setWatchlistProductIds(updatedWatchlist);
            userRepository.save(watcher);
        }
    }

    // Category Methods
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    public Category createCategory(Category category) {
        if (categoryRepository.findByName(category.getName()).isPresent()) {
            throw new IllegalArgumentException("Category name already exists!");
        }
        return categoryRepository.save(category);
    }

    private void validateDiscountPrice(Double price, Double discountPrice) {
        if (discountPrice == null) {
            return;
        }
        if (discountPrice < 0 || price == null || discountPrice >= price) {
            throw new IllegalArgumentException(
                    "Offer price must be zero or greater and lower than regular price.");
        }
    }

    private String escapeRegex(String input) {
        return input.replaceAll("([\\\\.^$|?*+()\\[\\]{}])", "\\\\$1");
    }

    // Helper: Haversine distance calculator
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        double earthRadius = 6371; // km
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return earthRadius * c;
    }
}
