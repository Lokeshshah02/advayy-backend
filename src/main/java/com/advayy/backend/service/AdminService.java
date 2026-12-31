package com.advayy.backend.service;

import com.advayy.backend.dto.request.AdminProductUpdateRequest;
import com.advayy.backend.dto.request.AdminStoreStatusRequest;
import com.advayy.backend.dto.response.AdminDashboardResponse;
import com.advayy.backend.dto.response.AdminOrderItem;
import com.advayy.backend.dto.response.AdminProductItem;
import com.advayy.backend.dto.response.AdminStoreItem;
import com.advayy.backend.dto.response.AdminUserItem;
import com.advayy.backend.model.AdminAuditLog;
import com.advayy.backend.model.Category;
import com.advayy.backend.model.ComplaintStatus;
import com.advayy.backend.model.DeletedProfile;
import com.advayy.backend.model.DeliveryRequest;
import com.advayy.backend.model.DeliveryStatus;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.PaymentStatus;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.RiderBookingStatus;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.AdminAuditLogRepository;
import com.advayy.backend.repository.CategoryRepository;
import com.advayy.backend.repository.DeletedProfileRepository;
import com.advayy.backend.repository.DeliveryRequestRepository;
import com.advayy.backend.repository.HelpComplaintRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.RiderBookingRepository;
import com.advayy.backend.repository.StoreRepository;
import com.advayy.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AdminService {

    private static final int LOW_STOCK_THRESHOLD = 5;
    private static final int TREND_DAYS = 14;
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DeletedProfileRepository deletedProfileRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private DeliveryRequestRepository deliveryRequestRepository;

    @Autowired
    private HelpComplaintRepository helpComplaintRepository;

    @Autowired(required = false)
    private RiderBookingRepository riderBookingRepository;

    @Autowired(required = false)
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private StoreService storeService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AuthService authService;

    /**
     * Computes platform-wide metrics, outcome distributions, 14-day trends, and operational alerts.
     */
    public AdminDashboardResponse getDashboardMetrics() {
        List<User> users = userRepository.findAll();
        List<DeletedProfile> deletedProfiles = deletedProfileRepository.findAllByOrderByDeletedAtDesc();
        List<Store> stores = storeRepository.findAll();
        List<Product> products = productRepository.findAll();
        List<Category> categories = categoryRepository.findAll();
        List<Order> orders = orderRepository.findAll();
        List<DeliveryRequest> deliveries = deliveryRequestRepository.findAll();
        List<HelpComplaint> complaints = helpComplaintRepository.findAllByOrderByCreatedAtDesc();
        List<RiderBooking> riderBookings = riderBookingRepository != null
                ? riderBookingRepository.findAllByOrderByCreatedAtDesc()
                : List.of();

        long customerCount = countUsersByRole(users, UserRole.USER);
        long storeManagerCount = countUsersByRole(users, UserRole.STORE_MANAGER);
        long deliveryPartnerCount = countUsersByRole(users, UserRole.DELIVERY_PARTNER);
        long adminCount = countUsersByRole(users, UserRole.ADMIN);

        Instant now = Instant.now();
        long openStores = stores.stream().filter(storeService::isStoreEffectivelyOpen).count();
        long pausedStores = stores.stream()
                .filter(s -> s.getPausedUntil() != null && s.getPausedUntil().isAfter(now))
                .count();

        long availableProducts = products.stream().filter(p -> Boolean.TRUE.equals(p.getIsAvailable())).count();
        long outOfStockProducts = products.stream()
                .filter(p -> p.getStock() == null || p.getStock() <= 0 || !Boolean.TRUE.equals(p.getIsAvailable()))
                .count();
        long lowStockProducts = products.stream()
                .filter(p -> p.getStock() != null && p.getStock() > 0 && p.getStock() <= LOW_STOCK_THRESHOLD)
                .count();
        long discountedProducts = products.stream()
                .filter(p -> p.getDiscountPrice() != null && p.getPrice() != null && p.getDiscountPrice() < p.getPrice())
                .count();

        long completedOrders = orders.stream().filter(o -> o.getStatus() == OrderStatus.DELIVERED).count();
        long failedOrders = orders.stream().filter(this::isOrderFailed).count();
        long pendingOrders = orders.stream().filter(this::isOrderPending).count();
        long selfPickupOrders = orders.stream().filter(Order::isSelfPickup).count();
        long deliveryOrders = orders.size() - selfPickupOrders;

        double grossGmv = round2(orders.stream().mapToDouble(o -> safeDouble(o.getTotal())).sum());
        double completedRevenue = round2(orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.DELIVERED)
                .mapToDouble(o -> safeDouble(o.getTotal()))
                .sum());
        double failedOrderValue = round2(orders.stream()
                .filter(this::isOrderFailed)
                .mapToDouble(o -> safeDouble(o.getTotal()))
                .sum());
        double totalDeliveryFees = round2(orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.DELIVERED && !o.isSelfPickup())
                .mapToDouble(o -> safeDouble(o.getDeliveryFee()))
                .sum());
        double averageOrderValue = orders.isEmpty() ? 0.0 : round2(grossGmv / orders.size());
        double completionRatePercent = orders.isEmpty() ? 0.0 : round2((completedOrders * 100.0) / orders.size());
        double failureRatePercent = orders.isEmpty() ? 0.0 : round2((failedOrders * 100.0) / orders.size());

        long completedDeliveries = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.DELIVERED).count();
        long rejectedDeliveries = deliveries.stream().filter(d -> d.getStatus() == DeliveryStatus.REJECTED).count();

        long requestedRiderBookings = riderBookings.stream().filter(b -> b.getStatus() == RiderBookingStatus.REQUESTED).count();
        long activeRiderBookings = riderBookings.stream()
                .filter(b -> b.getStatus() == RiderBookingStatus.ACCEPTED || b.getStatus() == RiderBookingStatus.ACTIVE)
                .count();
        long completedRiderBookings = riderBookings.stream().filter(b -> b.getStatus() == RiderBookingStatus.COMPLETED).count();
        long cancelledRiderBookings = riderBookings.stream().filter(b -> b.getStatus() == RiderBookingStatus.CANCELLED).count();
        long totalBookedRiderHours = riderBookings.stream()
                .filter(b -> b.getStatus() != RiderBookingStatus.CANCELLED)
                .mapToLong(RiderBooking::getDurationHours)
                .sum();
        double riderBookingRevenue = round2(riderBookings.stream()
                .filter(b -> b.getStatus() != RiderBookingStatus.CANCELLED)
                .mapToDouble(RiderBooking::getTotalPrice)
                .sum());
        long totalBulkDispatched = riderBookings.stream()
                .filter(b -> b.getStatus() != RiderBookingStatus.CANCELLED)
                .mapToLong(b -> b.getBulkOrdersDispatched() > 0 ? b.getBulkOrdersDispatched() : b.getEstimatedBulkOrders())
                .sum();
        double averageOrdersPerBookedHour = totalBookedRiderHours > 0
                ? round2((double) totalBulkDispatched / totalBookedRiderHours)
                : 0.0;

        Map<String, Long> bookingDurationBreakdown = new LinkedHashMap<>();
        bookingDurationBreakdown.put("1 hr (₹200)", riderBookings.stream().filter(b -> b.getDurationHours() == 1).count());
        bookingDurationBreakdown.put("2 hrs (₹400)", riderBookings.stream().filter(b -> b.getDurationHours() == 2).count());
        bookingDurationBreakdown.put("3+ hrs (₹600+)", riderBookings.stream().filter(b -> b.getDurationHours() >= 3).count());

        long openComplaints = complaints.stream().filter(c -> c.getStatus() == ComplaintStatus.OPEN).count();
        long inReviewComplaints = complaints.stream().filter(c -> c.getStatus() == ComplaintStatus.IN_REVIEW).count();
        long resolvedComplaints = complaints.stream()
                .filter(c -> c.getStatus() == ComplaintStatus.RESOLVED || c.getStatus() == ComplaintStatus.CLOSED)
                .count();

        Map<String, Long> ordersByStatus = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            ordersByStatus.put(status.name(), orders.stream().filter(o -> o.getStatus() == status).count());
        }

        Map<String, Long> paymentMethodBreakdown = new LinkedHashMap<>();
        for (PaymentMethod method : PaymentMethod.values()) {
            paymentMethodBreakdown.put(method.name(), orders.stream().filter(o -> o.getPaymentMethod() == method).count());
        }

        Map<String, Long> paymentStatusBreakdown = new LinkedHashMap<>();
        for (PaymentStatus status : PaymentStatus.values()) {
            paymentStatusBreakdown.put(status.name(), orders.stream().filter(o -> o.getPaymentStatus() == status).count());
        }

        Map<String, Store> storeById = stores.stream().collect(Collectors.toMap(Store::getId, s -> s, (a, b) -> a));
        Map<String, User> userById = users.stream().collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        return AdminDashboardResponse.builder()
                .totalUsers(users.size())
                .customerCount(customerCount)
                .storeManagerCount(storeManagerCount)
                .deliveryPartnerCount(deliveryPartnerCount)
                .adminCount(adminCount)
                .deletedProfilesCount(deletedProfiles.size())
                .totalStores(stores.size())
                .openStores(openStores)
                .pausedStores(pausedStores)
                .totalProducts(products.size())
                .availableProducts(availableProducts)
                .lowStockProducts(lowStockProducts)
                .outOfStockProducts(outOfStockProducts)
                .discountedProducts(discountedProducts)
                .totalOrders(orders.size())
                .pendingOrders(pendingOrders)
                .completedOrders(completedOrders)
                .failedOrders(failedOrders)
                .selfPickupOrders(selfPickupOrders)
                .deliveryOrders(deliveryOrders)
                .grossGmv(grossGmv)
                .completedRevenue(completedRevenue)
                .failedOrderValue(failedOrderValue)
                .averageOrderValue(averageOrderValue)
                .totalDeliveryFees(totalDeliveryFees)
                .completionRatePercent(completionRatePercent)
                .failureRatePercent(failureRatePercent)
                .totalDeliveries(deliveries.size())
                .completedDeliveries(completedDeliveries)
                .rejectedDeliveries(rejectedDeliveries)
                .totalRiderBookings(riderBookings.size())
                .requestedRiderBookings(requestedRiderBookings)
                .activeRiderBookings(activeRiderBookings)
                .completedRiderBookings(completedRiderBookings)
                .cancelledRiderBookings(cancelledRiderBookings)
                .totalBookedRiderHours(totalBookedRiderHours)
                .riderBookingRevenue(riderBookingRevenue)
                .averageOrdersPerBookedHour(averageOrdersPerBookedHour)
                .openComplaints(openComplaints)
                .inReviewComplaints(inReviewComplaints)
                .resolvedComplaints(resolvedComplaints)
                .ordersByStatus(ordersByStatus)
                .paymentMethodBreakdown(paymentMethodBreakdown)
                .paymentStatusBreakdown(paymentStatusBreakdown)
                .bookingDurationBreakdown(bookingDurationBreakdown)
                .dailyTrend(buildDailyTrend(orders, users))
                .topStores(buildTopStores(stores, products, orders))
                .lowStockAlerts(buildLowStockAlerts(products, storeById))
                .categoryInsights(buildCategoryInsights(categories, products))
                .driverPerformance(buildDriverPerformance(deliveries, userById))
                .build();
    }

    public List<AdminUserItem> getAllUsers(UserRole role, String search) {
        List<User> users = userRepository.findAll();
        List<Store> stores = storeRepository.findAll();
        List<Order> orders = orderRepository.findAll();

        Map<String, Long> storeCountByManager = stores.stream()
                .filter(s -> s.getManagerId() != null)
                .collect(Collectors.groupingBy(Store::getManagerId, Collectors.counting()));

        Map<String, Long> orderCountByUser = orders.stream()
                .filter(o -> o.getUserId() != null)
                .collect(Collectors.groupingBy(Order::getUserId, Collectors.counting()));

        String normalizedSearch = normalizeSearch(search);

        return users.stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> normalizedSearch == null
                        || containsIgnoreCase(u.getName(), normalizedSearch)
                        || containsIgnoreCase(u.getEmail(), normalizedSearch)
                        || containsIgnoreCase(u.getPhone(), normalizedSearch))
                .sorted(Comparator.comparing(User::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(u -> AdminUserItem.builder()
                        .id(u.getId())
                        .name(u.getName())
                        .email(u.getEmail())
                        .phone(u.getPhone())
                        .role(u.getRole())
                        .avatar(u.getAvatar())
                        .address(u.getAddress())
                        .latitude(u.getLocation() != null ? u.getLocation().getY() : null)
                        .longitude(u.getLocation() != null ? u.getLocation().getX() : null)
                        .ownedStoresCount(storeCountByManager.getOrDefault(u.getId(), 0L))
                        .ordersCount(orderCountByUser.getOrDefault(u.getId(), 0L))
                        .walletBalance(u.getWalletBalance() != null ? u.getWalletBalance() : 0.0)
                        .createdAt(u.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    public AdminUserItem updateUserRole(String userId, UserRole newRole, User actor) {
        if (Objects.equals(actor.getId(), userId) && newRole != UserRole.ADMIN) {
            throw new IllegalStateException("Admins cannot demote their own active session account.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
        user.setRole(newRole);
        User saved = userRepository.save(user);
        recordAudit(actor, "UPDATE_USER_ROLE", "USER", saved.getEmail(), "Role set to " + newRole.name());
        return AdminUserItem.builder()
                .id(saved.getId())
                .name(saved.getName())
                .email(saved.getEmail())
                .phone(saved.getPhone())
                .role(saved.getRole())
                .avatar(saved.getAvatar())
                .address(saved.getAddress())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    public void deleteUserByAdmin(String userId, String reason, User admin) {
        if (Objects.equals(admin.getId(), userId)) {
            throw new IllegalStateException("Admins cannot delete their own active account.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
        String note = (reason != null && !reason.isBlank()) ? reason.trim() : "Removed by admin (" + admin.getEmail() + ")";
        authService.archiveAndDeleteUser(user, "ADMIN:" + admin.getEmail(), note);
        recordAudit(admin, "DELETE_USER", "USER", user.getEmail(), note);
    }

    public List<DeletedProfile> getDeletedProfiles(String search) {
        String normalizedSearch = normalizeSearch(search);
        return deletedProfileRepository.findAllByOrderByDeletedAtDesc().stream()
                .filter(d -> normalizedSearch == null
                        || containsIgnoreCase(d.getName(), normalizedSearch)
                        || containsIgnoreCase(d.getEmail(), normalizedSearch)
                        || containsIgnoreCase(d.getPhone(), normalizedSearch))
                .collect(Collectors.toList());
    }

    public List<AdminOrderItem> getAllOrders(String outcome, OrderStatus status, PaymentMethod paymentMethod, String search) {
        Map<String, User> usersById = userRepository.findAll().stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        String normalizedOutcome = outcome == null ? null : outcome.trim().toUpperCase(Locale.ROOT);
        String normalizedSearch = normalizeSearch(search);

        return orderRepository.findAll().stream()
                .filter(o -> status == null || o.getStatus() == status)
                .filter(o -> paymentMethod == null || o.getPaymentMethod() == paymentMethod)
                .filter(o -> matchesOutcome(o, normalizedOutcome))
                .filter(o -> {
                    if (normalizedSearch == null) {
                        return true;
                    }
                    User customer = usersById.get(o.getUserId());
                    return containsIgnoreCase(o.getId(), normalizedSearch)
                            || containsIgnoreCase(o.getStoreName(), normalizedSearch)
                            || (customer != null && (containsIgnoreCase(customer.getName(), normalizedSearch)
                            || containsIgnoreCase(customer.getEmail(), normalizedSearch)));
                })
                .sorted(Comparator.comparing(Order::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(o -> {
                    User customer = usersById.get(o.getUserId());
                    return AdminOrderItem.builder()
                            .id(o.getId())
                            .userId(o.getUserId())
                            .customerName(customer != null ? customer.getName() : "Deleted / Unknown User")
                            .customerEmail(customer != null ? customer.getEmail() : null)
                            .storeId(o.getStoreId())
                            .storeName(o.getStoreName())
                            .items(o.getItems())
                            .subtotal(o.getSubtotal())
                            .deliveryFee(o.getDeliveryFee())
                            .total(o.getTotal())
                            .status(o.getStatus())
                            .outcomeCategory(resolveOutcomeCategory(o))
                            .paymentMethod(o.getPaymentMethod())
                            .paymentStatus(o.getPaymentStatus())
                            .cancelledBy(o.getCancelledBy())
                            .selfPickup(o.isSelfPickup())
                            .deliverySlot(o.getDeliverySlot())
                            .substitutionPreference(o.getSubstitutionPreference())
                            .substitutionNote(o.getSubstitutionNote())
                            .couponCode(o.getCouponCode())
                            .discountAmount(o.getDiscountAmount())
                            .walletAmountUsed(o.getWalletAmountUsed())
                            .deliveryPartnerId(o.getDeliveryPartnerId())
                            .deliveryPartnerName(o.getDeliveryPartnerName())
                            .createdAt(o.getCreatedAt())
                            .updatedAt(o.getUpdatedAt())
                            .build();
                })
                .collect(Collectors.toList());
    }

    public Order updateOrderStatusByAdmin(String orderId, OrderStatus status, User admin) {
        Order updated = orderService.updateOrderStatus(orderId, status, admin.getId(), "ADMIN", null);
        recordAudit(admin, "UPDATE_ORDER_STATUS", "ORDER", orderId, "Order status -> " + status.name());
        return updated;
    }

    public List<AdminStoreItem> getAllStores(String search) {
        List<Store> stores = storeRepository.findAll();
        List<Product> products = productRepository.findAll();
        List<Order> orders = orderRepository.findAll();
        Map<String, User> usersById = userRepository.findAll().stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        Map<String, Long> productCounts = products.stream()
                .filter(p -> p.getStoreId() != null)
                .collect(Collectors.groupingBy(Product::getStoreId, Collectors.counting()));

        Map<String, List<Order>> ordersByStore = orders.stream()
                .filter(o -> o.getStoreId() != null)
                .collect(Collectors.groupingBy(Order::getStoreId));

        String normalizedSearch = normalizeSearch(search);

        return stores.stream()
                .filter(s -> normalizedSearch == null
                        || containsIgnoreCase(s.getName(), normalizedSearch)
                        || (s.getAddress() != null && containsIgnoreCase(s.getAddress().getCity(), normalizedSearch)))
                .map(s -> {
                    User manager = usersById.get(s.getManagerId());
                    List<Order> storeOrders = ordersByStore.getOrDefault(s.getId(), List.of());
                    double rev = round2(storeOrders.stream()
                            .filter(o -> o.getStatus() == OrderStatus.DELIVERED)
                            .mapToDouble(o -> safeDouble(o.getTotal()))
                            .sum());

                    return AdminStoreItem.builder()
                            .id(s.getId())
                            .name(s.getName())
                            .description(s.getDescription())
                            .managerId(s.getManagerId())
                            .managerName(manager != null ? manager.getName() : "Unknown")
                            .managerEmail(manager != null ? manager.getEmail() : null)
                            .address(s.getAddress())
                            .categories(s.getCategories())
                            .rating(s.getRating())
                            .totalReviews(s.getTotalReviews())
                            .open(Boolean.TRUE.equals(s.getIsOpen()))
                            .effectivelyOpen(storeService.isStoreEffectivelyOpen(s))
                            .verified(s.getVerified() == null || Boolean.TRUE.equals(s.getVerified()))
                            .pausedUntil(s.getPausedUntil())
                            .deliveryRadius(s.getDeliveryRadius())
                            .productCount(productCounts.getOrDefault(s.getId(), 0L))
                            .totalOrders(storeOrders.size())
                            .revenue(rev)
                            .build();
                })
                .sorted(Comparator.comparingDouble(AdminStoreItem::getRevenue).reversed())
                .collect(Collectors.toList());
    }

    public Store updateStoreStatusByAdmin(String storeId, AdminStoreStatusRequest request) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new IllegalArgumentException("Store not found."));

        if (request.getPauseMinutes() != null) {
            if (request.getPauseMinutes() <= 0) {
                store.setPausedUntil(null);
                store.setIsOpen(true);
            } else {
                store.setPausedUntil(Instant.now().plusSeconds(request.getPauseMinutes() * 60L));
            }
        }
        if (request.getOpen() != null) {
            store.setIsOpen(request.getOpen());
            if (Boolean.TRUE.equals(request.getOpen())) {
                store.setPausedUntil(null);
            }
        }
        if (request.getVerified() != null) {
            store.setVerified(request.getVerified());
        }
        return storeRepository.save(store);
    }

    public List<AdminAuditLog> getAuditLogs() {
        if (adminAuditLogRepository == null) {
            return List.of();
        }
        return adminAuditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }

    public void logAdminAction(User actor, String action, String targetType, String targetId, String details) {
        recordAudit(actor, action, targetType, targetId, details);
    }

    private void recordAudit(User actor, String action, String targetType, String targetId, String details) {
        if (adminAuditLogRepository == null) {
            return;
        }
        adminAuditLogRepository.save(AdminAuditLog.builder()
                .actorId(actor != null ? actor.getId() : "system")
                .actorEmail(actor != null ? actor.getEmail() : "system")
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .details(details)
                .createdAt(Instant.now())
                .build());
    }

    public void deleteStoreByAdmin(String storeId) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new IllegalArgumentException("Store not found."));
        List<Product> products = productRepository.findByStoreId(storeId);
        if (!products.isEmpty()) {
            productRepository.deleteAll(products);
        }
        storeRepository.delete(store);
    }

    public List<AdminProductItem> getAllProducts(String filter, String storeId, String search) {
        Map<String, String> storeNames = storeRepository.findAll().stream()
                .collect(Collectors.toMap(Store::getId, Store::getName, (a, b) -> a));
        Map<String, String> categoryNames = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));

        String normalizedFilter = filter == null ? "ALL" : filter.trim().toUpperCase(Locale.ROOT);
        String normalizedSearch = normalizeSearch(search);

        return productRepository.findAll().stream()
                .filter(p -> storeId == null || storeId.isBlank() || storeId.equals(p.getStoreId()))
                .filter(p -> matchesProductFilter(p, normalizedFilter))
                .filter(p -> normalizedSearch == null
                        || containsIgnoreCase(p.getName(), normalizedSearch)
                        || containsIgnoreCase(storeNames.get(p.getStoreId()), normalizedSearch))
                .map(p -> AdminProductItem.builder()
                        .id(p.getId())
                        .storeId(p.getStoreId())
                        .storeName(storeNames.getOrDefault(p.getStoreId(), "Unknown Store"))
                        .categoryId(p.getCategoryId())
                        .categoryName(categoryNames.getOrDefault(p.getCategoryId(), "Uncategorized"))
                        .name(p.getName())
                        .description(p.getDescription())
                        .price(p.getPrice())
                        .discountPrice(p.getDiscountPrice())
                        .rating(p.getRating())
                        .image(p.getImage())
                        .tags(p.getTags())
                        .stock(p.getStock())
                        .unitQuantity(p.getUnitQuantity())
                        .unit(p.getUnit())
                        .available(Boolean.TRUE.equals(p.getIsAvailable()))
                        .build())
                .collect(Collectors.toList());
    }

    public Product updateProductByAdmin(String productId, AdminProductUpdateRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found."));

        if (request.getPrice() != null) {
            if (request.getPrice() < 0) {
                throw new IllegalArgumentException("Price cannot be negative.");
            }
            product.setPrice(request.getPrice());
        }
        if (request.getDiscountPrice() != null) {
            if (request.getDiscountPrice() < 0) {
                throw new IllegalArgumentException("Discount price cannot be negative.");
            }
            product.setDiscountPrice(request.getDiscountPrice() > 0 ? request.getDiscountPrice() : null);
        }
        if (request.getStock() != null) {
            if (request.getStock() < 0) {
                throw new IllegalArgumentException("Stock cannot be negative.");
            }
            product.setStock(request.getStock());
            if (request.getAvailable() == null) {
                product.setIsAvailable(request.getStock() > 0);
            }
        }
        if (request.getAvailable() != null) {
            product.setIsAvailable(request.getAvailable());
        }
        return productRepository.save(product);
    }

    public void deleteProductByAdmin(String productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found."));
        productRepository.delete(product);
    }

    public List<DeliveryRequest> getAllDeliveries(DeliveryStatus status) {
        return deliveryRequestRepository.findAll().stream()
                .filter(d -> status == null || d.getStatus() == status)
                .sorted(Comparator.comparing(DeliveryRequest::getAssignedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    public List<RiderBooking> getAllRiderBookings(RiderBookingStatus status, String search) {
        if (riderBookingRepository == null) {
            return List.of();
        }
        String normalizedSearch = normalizeSearch(search);
        return riderBookingRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(b -> status == null || b.getStatus() == status)
                .filter(b -> normalizedSearch == null
                        || containsIgnoreCase(b.getBookingCode(), normalizedSearch)
                        || containsIgnoreCase(b.getStoreName(), normalizedSearch)
                        || containsIgnoreCase(b.getStoreCity(), normalizedSearch)
                        || containsIgnoreCase(b.getManagerName(), normalizedSearch)
                        || containsIgnoreCase(b.getDeliveryPartnerName(), normalizedSearch))
                .collect(Collectors.toList());
    }

    private long countUsersByRole(List<User> users, UserRole role) {
        return users.stream().filter(u -> u.getRole() == role).count();
    }

    private boolean isOrderFailed(Order order) {
        return order.getStatus() == OrderStatus.CANCELLED || order.getPaymentStatus() == PaymentStatus.REFUNDED;
    }

    private boolean isOrderPending(Order order) {
        return order.getStatus() != OrderStatus.DELIVERED && order.getStatus() != OrderStatus.CANCELLED;
    }

    private boolean matchesOutcome(Order order, String outcome) {
        if (outcome == null || outcome.isBlank() || "ALL".equals(outcome)) {
            return true;
        }
        return resolveOutcomeCategory(order).equals(outcome);
    }

    private String resolveOutcomeCategory(Order order) {
        if (order.getStatus() == OrderStatus.DELIVERED) {
            return "SUCCESS";
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return "FAILURE";
        }
        return "PENDING";
    }

    private boolean matchesProductFilter(Product product, String filter) {
        return switch (filter) {
            case "LOW_STOCK" -> product.getStock() != null && product.getStock() > 0 && product.getStock() <= LOW_STOCK_THRESHOLD;
            case "OUT_OF_STOCK" -> product.getStock() == null || product.getStock() <= 0 || !Boolean.TRUE.equals(product.getIsAvailable());
            case "DISCOUNTED" -> product.getDiscountPrice() != null && product.getPrice() != null && product.getDiscountPrice() < product.getPrice();
            case "UNAVAILABLE" -> !Boolean.TRUE.equals(product.getIsAvailable());
            default -> true;
        };
    }

    private List<AdminDashboardResponse.DailyMetricPoint> buildDailyTrend(List<Order> orders, List<User> users) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Map<String, AdminDashboardResponse.DailyMetricPoint> byDate = new LinkedHashMap<>();
        for (int i = TREND_DAYS - 1; i >= 0; i--) {
            String key = DAY_FORMAT.format(today.minusDays(i));
            byDate.put(key, AdminDashboardResponse.DailyMetricPoint.builder().date(key).build());
        }

        for (Order order : orders) {
            if (order.getCreatedAt() == null) {
                continue;
            }
            String day = DAY_FORMAT.format(order.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate());
            AdminDashboardResponse.DailyMetricPoint point = byDate.get(day);
            if (point != null) {
                point.setOrders(point.getOrders() + 1);
                if (order.getStatus() == OrderStatus.DELIVERED) {
                    point.setCompletedOrders(point.getCompletedOrders() + 1);
                    point.setRevenue(round2(point.getRevenue() + safeDouble(order.getTotal())));
                } else if (order.getStatus() == OrderStatus.CANCELLED) {
                    point.setFailedOrders(point.getFailedOrders() + 1);
                }
            }
        }

        for (User user : users) {
            if (user.getCreatedAt() == null) {
                continue;
            }
            String day = DAY_FORMAT.format(user.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate());
            AdminDashboardResponse.DailyMetricPoint point = byDate.get(day);
            if (point != null) {
                point.setNewUsers(point.getNewUsers() + 1);
            }
        }
        return new ArrayList<>(byDate.values());
    }

    private List<AdminDashboardResponse.StoreSummaryItem> buildTopStores(
            List<Store> stores, List<Product> products, List<Order> orders) {
        Map<String, Long> productCounts = products.stream()
                .filter(p -> p.getStoreId() != null)
                .collect(Collectors.groupingBy(Product::getStoreId, Collectors.counting()));
        Map<String, List<Order>> ordersByStore = orders.stream()
                .filter(o -> o.getStoreId() != null)
                .collect(Collectors.groupingBy(Order::getStoreId));

        return stores.stream()
                .map(s -> {
                    List<Order> storeOrders = ordersByStore.getOrDefault(s.getId(), List.of());
                    double rev = round2(storeOrders.stream()
                            .filter(o -> o.getStatus() == OrderStatus.DELIVERED)
                            .mapToDouble(o -> safeDouble(o.getTotal()))
                            .sum());
                    return AdminDashboardResponse.StoreSummaryItem.builder()
                            .storeId(s.getId())
                            .name(s.getName())
                            .city(s.getAddress() != null ? s.getAddress().getCity() : null)
                            .open(storeService.isStoreEffectivelyOpen(s))
                            .rating(s.getRating())
                            .totalOrders(storeOrders.size())
                            .revenue(rev)
                            .productCount(productCounts.getOrDefault(s.getId(), 0L))
                            .build();
                })
                .sorted(Comparator.comparingDouble(AdminDashboardResponse.StoreSummaryItem::getRevenue).reversed())
                .limit(6)
                .collect(Collectors.toList());
    }

    private List<AdminDashboardResponse.LowStockProductItem> buildLowStockAlerts(
            List<Product> products, Map<String, Store> storeById) {
        return products.stream()
                .filter(p -> p.getStock() == null || p.getStock() <= LOW_STOCK_THRESHOLD)
                .sorted(Comparator.comparingInt(p -> p.getStock() != null ? p.getStock() : 0))
                .limit(10)
                .map(p -> {
                    Store store = storeById.get(p.getStoreId());
                    return AdminDashboardResponse.LowStockProductItem.builder()
                            .productId(p.getId())
                            .name(p.getName())
                            .storeId(p.getStoreId())
                            .storeName(store != null ? store.getName() : "Unknown Store")
                            .stock(p.getStock() != null ? p.getStock() : 0)
                            .price(p.getPrice())
                            .build();
                })
                .collect(Collectors.toList());
    }

    private List<AdminDashboardResponse.CategoryInsight> buildCategoryInsights(
            List<Category> categories, List<Product> products) {
        Map<String, List<Product>> byCategory = products.stream()
                .filter(p -> p.getCategoryId() != null)
                .collect(Collectors.groupingBy(Product::getCategoryId));

        return categories.stream()
                .map(c -> {
                    List<Product> catProducts = byCategory.getOrDefault(c.getId(), List.of());
                    long out = catProducts.stream()
                            .filter(p -> p.getStock() == null || p.getStock() <= 0 || !Boolean.TRUE.equals(p.getIsAvailable()))
                            .count();
                    return AdminDashboardResponse.CategoryInsight.builder()
                            .categoryId(c.getId())
                            .categoryName(c.getName())
                            .productCount(catProducts.size())
                            .outOfStockCount(out)
                            .build();
                })
                .sorted(Comparator.comparingLong(AdminDashboardResponse.CategoryInsight::getProductCount).reversed())
                .collect(Collectors.toList());
    }

    private List<AdminDashboardResponse.DriverPerformanceItem> buildDriverPerformance(
            List<DeliveryRequest> deliveries, Map<String, User> userById) {
        Map<String, List<DeliveryRequest>> byDriver = new HashMap<>();
        for (DeliveryRequest req : deliveries) {
            if (req.getDeliveryPartnerId() != null) {
                byDriver.computeIfAbsent(req.getDeliveryPartnerId(), k -> new ArrayList<>()).add(req);
            }
        }

        return byDriver.entrySet().stream()
                .map(entry -> {
                    String driverId = entry.getKey();
                    List<DeliveryRequest> trips = entry.getValue();
                    User driver = userById.get(driverId);
                    long completed = trips.stream().filter(d -> d.getStatus() == DeliveryStatus.DELIVERED).count();
                    long active = trips.stream().filter(d ->
                            d.getStatus() == DeliveryStatus.ACCEPTED
                                    || d.getStatus() == DeliveryStatus.PICKED_UP
                                    || d.getStatus() == DeliveryStatus.IN_TRANSIT).count();
                    long rejected = trips.stream().filter(d -> d.getStatus() == DeliveryStatus.REJECTED).count();
                    double earnings = round2(trips.stream()
                            .filter(d -> d.getStatus() == DeliveryStatus.DELIVERED)
                            .mapToDouble(d -> safeDouble(d.getEstimatedEarning()))
                            .sum());

                    return AdminDashboardResponse.DriverPerformanceItem.builder()
                            .driverId(driverId)
                            .driverName(driver != null ? driver.getName() : "Partner " + driverId)
                            .completedDeliveries(completed)
                            .activeDeliveries(active)
                            .rejectedDeliveries(rejected)
                            .totalEarnings(earnings)
                            .build();
                })
                .sorted(Comparator.comparingLong(AdminDashboardResponse.DriverPerformanceItem::getCompletedDeliveries).reversed())
                .limit(8)
                .collect(Collectors.toList());
    }

    private String normalizeSearch(String search) {
        if (search == null) {
            return null;
        }
        String trimmed = search.trim();
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    private boolean containsIgnoreCase(String value, String lowerNeedle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerNeedle);
    }

    private double safeDouble(Double value) {
        return value != null && Double.isFinite(value) ? value : 0.0;
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
