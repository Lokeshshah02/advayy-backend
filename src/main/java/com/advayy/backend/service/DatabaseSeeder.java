package com.advayy.backend.service;

import com.advayy.backend.config.MongoIndexConfig;
import com.advayy.backend.model.*;
import com.advayy.backend.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class DatabaseSeeder implements CommandLineRunner {

    private static final String SEEDED_STORE_NAME = "Advayy Daily Mart";
    private static final List<String> DEMO_STORE_IMAGES = List.of(
            "https://images.unsplash.com/photo-1578916171728-46686eac8d58?w=900",
            "https://images.unsplash.com/photo-1604719312566-8912e9227c6a?w=900",
            "https://images.unsplash.com/photo-1542838132-92c53300491e?w=900"
    );
    private static final Map<String, Double> DEMO_PRODUCT_RATINGS = Map.of(
            "Organic Bananas", 4.8,
            "Royal Gala Apples", 4.7,
            "Fresh Whole Milk", 4.6,
            "Amul Salted Butter", 4.8,
            "Premium Orange Juice", 4.5,
            "Coca Cola Can", 4.3,
            "Lays Classic Salted", 4.4,
            "Premium Basmati Rice", 4.7
    );

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired(required = false)
    private HelpService helpService;

    @Value("${advayy.admin.email:admin@advayy.com}")
    private String adminEmail;

    @Value("${advayy.admin.password:AdvayyAdmin@2027}")
    private String adminPassword;

    @Override
    public void run(String... args) throws Exception {
        ensureStoreLocationIndex();
        ensureDefaultAdminUser();
        if (helpService != null) {
            helpService.ensureDefaultHelpGuides();
        }
        // Seeding triggers only if categories collection is empty
        if (categoryRepository.count() == 0) {
            log.info("Starting database seeding operations for Advayy...");

            // 1. Seed Product Categories
            Category fruitsCategory = Category.builder().name("Fruits & Vegetables").icon("nutrition").build();
            Category dairyCategory = Category.builder().name("Dairy & Eggs").icon("egg").build();
            Category beveragesCategory = Category.builder().name("Beverages").icon("beer").build();
            Category snacksCategory = Category.builder().name("Snacks & Sweets").icon("ice-cream").build();
            Category groceryCategory = Category.builder().name("Groceries & Staples").icon("cart").build();

            categoryRepository.saveAll(Arrays.asList(fruitsCategory, dairyCategory, beveragesCategory, snacksCategory, groceryCategory));
            log.info("Seeded 5 product categories successfully.");

            // 2. Seed Users
            // End User Customer
            User customer = User.builder()
                    .name("Lokesh Kumar")
                    .email("user@advayy.com")
                    .password(passwordEncoder.encode("password123"))
                    .phone("+919876543210")
                    .role(UserRole.USER)
                    .avatar("https://api.dicebear.com/7.x/adventurer/svg?seed=Lokesh")
                    .address(Address.builder()
                            .line1("Flat 402, Green Glen Layout")
                            .line2("Bellandur")
                            .city("Bengaluru")
                            .state("Karnataka")
                            .pincode("560103")
                            .build())
                    .location(new GeoJsonPoint(77.67812, 12.92792)) // Bellandur coordinates (longitude, latitude)
                    .createdAt(Instant.now())
                    .build();

            // Store Manager
            User manager = User.builder()
                    .name("Ramesh Prasad")
                    .email("manager@advayy.com")
                    .password(passwordEncoder.encode("password123"))
                    .phone("+919876543211")
                    .role(UserRole.STORE_MANAGER)
                    .avatar("https://api.dicebear.com/7.x/adventurer/svg?seed=Ramesh")
                    .createdAt(Instant.now())
                    .build();

            // Delivery Partner
            User driver = User.builder()
                    .name("Suresh Das")
                    .email("driver@advayy.com")
                    .password(passwordEncoder.encode("password123"))
                    .phone("+919876543212")
                    .role(UserRole.DELIVERY_PARTNER)
                    .avatar("https://api.dicebear.com/7.x/adventurer/svg?seed=Suresh")
                    .location(new GeoJsonPoint(77.67920, 12.92850)) // Nearby driver location
                    .createdAt(Instant.now())
                    .build();

            userRepository.saveAll(Arrays.asList(customer, manager, driver));
            log.info("Seeded 3 user roles: user@advayy.com, manager@advayy.com, driver@advayy.com");

            // 3. Seed Store
            Store store = Store.builder()
                    .managerId(manager.getId())
                    .name(SEEDED_STORE_NAME)
                    .description("Your ultimate companion for fresh fruits, vegetables, beverages, and household staples.")
                    .image("https://images.unsplash.com/photo-1578916171728-46686eac8d58?q=80&w=600&auto=format&fit=crop")
                    .images(DEMO_STORE_IMAGES)
                    .address(Address.builder()
                            .line1("A-24, Outer Ring Road")
                            .line2("Bellandur Gate")
                            .city("Bengaluru")
                            .state("Karnataka")
                            .pincode("560103")
                            .build())
                    .location(new GeoJsonPoint(77.68045, 12.92984)) // Outer Ring Road coordinates
                    .categories(Arrays.asList(fruitsCategory.getId(), dairyCategory.getId(), beveragesCategory.getId(), snacksCategory.getId(), groceryCategory.getId()))
                    .rating(4.8)
                    .isOpen(true)
                    .openingTime("08:00 AM")
                    .closingTime("10:00 PM")
                    .deliveryRadius(6.0)
                    .build();

            storeRepository.save(store);
            log.info("Seeded Store 'Advayy Daily Mart' successfully.");

            // 4. Seed Products
            // Fruits & Vegetables
            Product bananas = Product.builder()
                    .storeId(store.getId())
                    .name("Organic Bananas")
                    .description("Fresh and sweet organic yellow bananas direct from sustainable local farms.")
                    .price(60.00)
                    .rating(4.8)
                    .discountPrice(48.00)
                    .image("https://images.unsplash.com/photo-1571771894821-ce9b6c11b08e?q=80&w=400&auto=format&fit=crop")
                    .categoryId(fruitsCategory.getId())
                    .tags(Arrays.asList("fresh", "organic", "banana", "fruits"))
                    .stock(150)
                    .isAvailable(true)
                    .unit("1 kg")
                    .build();

            Product apples = Product.builder()
                    .storeId(store.getId())
                    .name("Royal Gala Apples")
                    .description("Crisp, sweet, and red Royal Gala apples imported from Himachal orchards.")
                    .price(180.00)
                    .rating(4.7)
                    .discountPrice(165.00)
                    .image("https://images.unsplash.com/photo-1560806887-1e4cd0b6cbd6?q=80&w=400&auto=format&fit=crop")
                    .categoryId(fruitsCategory.getId())
                    .tags(Arrays.asList("fresh", "apple", "fruits", "red"))
                    .stock(80)
                    .isAvailable(true)
                    .unit("1 kg")
                    .build();

            // Dairy
            Product milk = Product.builder()
                    .storeId(store.getId())
                    .name("Fresh Whole Milk")
                    .description("Pasteurized homogenized cow milk loaded with nutrients and creaminess.")
                    .price(75.00)
                    .rating(4.6)
                    .image("https://images.unsplash.com/photo-1563636619-e9143da7973b?q=80&w=400&auto=format&fit=crop")
                    .categoryId(dairyCategory.getId())
                    .tags(Arrays.asList("dairy", "milk", "fresh", "cow"))
                    .stock(200)
                    .isAvailable(true)
                    .unit("1 Litre")
                    .build();

            Product butter = Product.builder()
                    .storeId(store.getId())
                    .name("Amul Salted Butter")
                    .description("Utterly butterly delicious pasteurized butter made from clean wholesome cream.")
                    .price(250.00)
                    .rating(4.8)
                    .discountPrice(242.00)
                    .image("https://images.unsplash.com/photo-1589985270826-4b7bb135bc9d?q=80&w=400&auto=format&fit=crop")
                    .categoryId(dairyCategory.getId())
                    .tags(Arrays.asList("dairy", "butter", "amul", "salted"))
                    .stock(100)
                    .isAvailable(true)
                    .unit("500 g")
                    .build();

            // Beverages
            Product orangeJuice = Product.builder()
                    .storeId(store.getId())
                    .name("Premium Orange Juice")
                    .description("100% pure squeezed orange juice with pulp. Zero added sugar or preservatives.")
                    .price(120.00)
                    .rating(4.5)
                    .discountPrice(99.00)
                    .image("https://images.unsplash.com/photo-1613478223719-2ab802602423?q=80&w=400&auto=format&fit=crop")
                    .categoryId(beveragesCategory.getId())
                    .tags(Arrays.asList("beverage", "juice", "orange", "fresh"))
                    .stock(60)
                    .isAvailable(true)
                    .unit("1 Litre")
                    .build();

            Product coke = Product.builder()
                    .storeId(store.getId())
                    .name("Coca Cola Can")
                    .description("Original carbonated soft drink served chilled for instant refreshment.")
                    .price(40.00)
                    .rating(4.3)
                    .image("https://images.unsplash.com/photo-1622483767028-3f66f32aef97?q=80&w=400&auto=format&fit=crop")
                    .categoryId(beveragesCategory.getId())
                    .tags(Arrays.asList("softdrink", "coke", "can", "chilled"))
                    .stock(300)
                    .isAvailable(true)
                    .unit("330 ml")
                    .build();

            // Snacks
            Product potatoChips = Product.builder()
                    .storeId(store.getId())
                    .name("Lays Classic Salted")
                    .description("Crispy, golden, salted potato chips sliced thin from fresh farm potatoes.")
                    .price(30.00)
                    .rating(4.4)
                    .image("https://images.unsplash.com/photo-1566478989037-eec170784d20?q=80&w=400&auto=format&fit=crop")
                    .categoryId(snacksCategory.getId())
                    .tags(Arrays.asList("snacks", "chips", "salted", "lays"))
                    .stock(400)
                    .isAvailable(true)
                    .unit("90 g")
                    .build();

            // Groceries
            Product rice = Product.builder()
                    .storeId(store.getId())
                    .name("Premium Basmati Rice")
                    .description("Long-grained, aromatic aged basmati rice perfect for biryani and pulao.")
                    .price(140.00)
                    .rating(4.7)
                    .discountPrice(125.00)
                    .image("https://images.unsplash.com/photo-1586201375761-83865001e31c?q=80&w=400&auto=format&fit=crop")
                    .categoryId(groceryCategory.getId())
                    .tags(Arrays.asList("groceries", "staples", "rice", "basmati"))
                    .stock(250)
                    .isAvailable(true)
                    .unit("1 kg")
                    .build();

            productRepository.saveAll(Arrays.asList(bananas, apples, milk, butter, orangeJuice, coke, potatoChips, rice));
            log.info("Seeded 8 product items successfully.");
            
            log.info("Database seeding successfully completed for Advayy-Backend!");
        } else {
            updateSeededDemoPresentationData();
            log.info("Database already seeded with categories, skipping database seeder runner.");
        }
    }

    private void ensureStoreLocationIndex() {
        MongoIndexConfig.ensureStoreLocationIndex(mongoTemplate);
    }

    private void ensureDefaultAdminUser() {
        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            return;
        }
        if (userRepository.findByEmail(adminEmail.trim()).isEmpty()) {
            User admin = User.builder()
                    .name("Advayy Admin")
                    .email(adminEmail.trim())
                    .password(passwordEncoder.encode(adminPassword))
                    .phone("+910000000000")
                    .role(UserRole.ADMIN)
                    .createdAt(Instant.now())
                    .build();
            userRepository.save(admin);
            log.info("Provisioned default ADMIN account for Advayy Command: {}", adminEmail.trim());
        }
    }

    private void updateSeededDemoPresentationData() {
        storeRepository.findByName(SEEDED_STORE_NAME).ifPresent(store -> {
            List<String> images = new ArrayList<>();
            if (store.getImages() != null) {
                store.getImages().forEach(image -> addDistinctImage(images, image));
            }
            if (store.getImage() != null && !store.getImage().isBlank()) {
                addDistinctImage(images, store.getImage());
            }
            for (String image : DEMO_STORE_IMAGES) {
                if (images.size() >= DEMO_STORE_IMAGES.size()) {
                    break;
                }
                addDistinctImage(images, image);
            }
            store.setImages(images);
            storeRepository.save(store);

            List<Product> products = productRepository.findByStoreId(store.getId());
            products.forEach(product -> {
                Double rating = DEMO_PRODUCT_RATINGS.get(product.getName());
                if (product.getRating() == null && rating != null) {
                    product.setRating(rating);
                }
            });
            productRepository.saveAll(products);
        });
    }

    private void addDistinctImage(List<String> images, String image) {
        if (image == null || image.isBlank()) {
            return;
        }
        String imagePath = image.split("\\?", 2)[0];
        boolean alreadyPresent = images.stream()
                .map(existingImage -> existingImage.split("\\?", 2)[0])
                .anyMatch(imagePath::equals);
        if (!alreadyPresent) {
            images.add(image);
        }
    }
}
