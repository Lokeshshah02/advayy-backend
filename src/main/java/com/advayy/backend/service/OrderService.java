package com.advayy.backend.service;

import com.advayy.backend.dto.request.OrderRequest;
import com.advayy.backend.dto.request.SubstituteOrderItemRequest;
import com.advayy.backend.model.*;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrderService {

    private static final SecureRandom PICKUP_CODE_RANDOM = new SecureRandom();

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StoreService storeService;

    @Autowired
    private DeliveryService deliveryService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private SocketIOService socketIOService;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private PromoCouponService promoCouponService;

    @Transactional
    public Order placeOrder(OrderRequest request, String userId) {
        Store store = storeService.getStoreById(request.getStoreId());
        boolean selfPickup = request.isSelfPickup();
        if (!selfPickup && !hasCompleteDeliveryAddress(request.getDeliveryAddress())) {
            throw new IllegalArgumentException("A complete delivery address is required for delivery orders.");
        }

        List<OrderItem> orderItems = new ArrayList<>();
        double subtotal = 0.0;

        for (OrderRequest.OrderItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found with ID: " + itemRequest.getProductId()));

            if (!product.getStoreId().equals(store.getId())) {
                throw new IllegalArgumentException("Product " + product.getName() + " does not belong to the selected store!");
            }

            if (!product.getIsAvailable() || product.getStock() < itemRequest.getQuantity()) {
                throw new IllegalArgumentException("Product " + product.getName() + " is out of stock or insufficient quantities available!");
            }

            // Decrement Stock
            product.setStock(product.getStock() - itemRequest.getQuantity());
            if (product.getStock() == 0) {
                product.setIsAvailable(false);
            }
            productRepository.save(product);

            double price = product.getDiscountPrice() != null ? product.getDiscountPrice() : product.getPrice();
            double total = price * itemRequest.getQuantity();
            subtotal += total;

            orderItems.add(OrderItem.builder()
                    .productId(product.getId())
                    .productName(product.getName())
                    .quantity(itemRequest.getQuantity())
                    .price(price)
                    .total(total)
                    .build());
        }

        // Standard flat ₹30 delivery fee, or dynamically set
        double deliveryFee = selfPickup ? 0.0 : 30.00;
        double discountAmount = 0.0;
        String appliedCoupon = null;
        if (request.getCouponCode() != null && !request.getCouponCode().isBlank() && promoCouponService != null) {
            appliedCoupon = request.getCouponCode().trim().toUpperCase(java.util.Locale.ROOT);
            discountAmount = promoCouponService.calculateDiscount(appliedCoupon, store.getId(), subtotal);
        }

        double preWalletTotal = Math.max(0.0, subtotal + deliveryFee - discountAmount);
        double walletUsed = 0.0;
        if (request.isUseWalletCredit() && userRepository != null) {
            User customer = userRepository.findById(userId).orElse(null);
            if (customer != null && customer.getWalletBalance() != null && customer.getWalletBalance() > 0 && preWalletTotal > 0) {
                walletUsed = Math.round(Math.min(customer.getWalletBalance(), preWalletTotal) * 100.0) / 100.0;
                customer.setWalletBalance(Math.round((customer.getWalletBalance() - walletUsed) * 100.0) / 100.0);
                userRepository.save(customer);
            }
        }

        double grandTotal = Math.round(Math.max(0.0, preWalletTotal - walletUsed) * 100.0) / 100.0;
        String deliverySlot = (request.getDeliverySlot() != null && !request.getDeliverySlot().isBlank())
                ? request.getDeliverySlot().trim()
                : "INSTANT";
        String substitutionPreference = (request.getSubstitutionPreference() != null && !request.getSubstitutionPreference().isBlank())
                ? request.getSubstitutionPreference().trim()
                : "REMOVE_UNAVAILABLE";
        String pickupCode = selfPickup
                ? String.format("%04d", 1000 + PICKUP_CODE_RANDOM.nextInt(9000))
                : null;
        String deliveryCode = !selfPickup
                ? String.format("%04d", 1000 + PICKUP_CODE_RANDOM.nextInt(9000))
                : null;
        Double storeLatitude = store.getLocation() != null ? store.getLocation().getY() : null;
        Double storeLongitude = store.getLocation() != null ? store.getLocation().getX() : null;

        PaymentMethod paymentMethod = request.getPaymentMethod() != null
                ? request.getPaymentMethod()
                : PaymentMethod.COD;
        PaymentStatus paymentStatus = paymentMethod == PaymentMethod.COD
                ? PaymentStatus.PENDING
                : PaymentStatus.PAID;

        Order order = Order.builder()
                .userId(userId)
                .storeId(store.getId())
                .storeName(store.getName())
                .items(orderItems)
                .subtotal(subtotal)
                .deliveryFee(deliveryFee)
                .total(grandTotal)
                .status(OrderStatus.PLACED)
                .paymentMethod(paymentMethod)
                .paymentStatus(paymentStatus)
                .selfPickup(selfPickup)
                .pickupCode(pickupCode)
                .deliveryCode(deliveryCode)
                .storeLatitude(storeLatitude)
                .storeLongitude(storeLongitude)
                .deliveryAddress(request.getDeliveryAddress())
                .deliverySlot(deliverySlot)
                .substitutionPreference(substitutionPreference)
                .couponCode(appliedCoupon)
                .discountAmount(discountAmount)
                .walletAmountUsed(walletUsed)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        Order savedOrder = orderRepository.save(order);

        // Notify Store Manager in-app
        Map<String, Object> notificationData = new HashMap<>();
        notificationData.put("orderId", savedOrder.getId());
        notificationData.put("storeId", store.getId());
        
        notificationService.sendNotification(
                store.getManagerId(),
                NotificationType.NEW_ORDER,
                "New Order Received!",
                "You have received a new order of ₹" + grandTotal,
                notificationData
        );

        // Web socket push status
        socketIOService.broadcastOrderStatusUpdate(savedOrder.getId(), OrderStatus.PLACED.name());

        return savedOrder;
    }

    public Order getOrderById(String id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Order not found with ID: " + id));
    }

    public List<Order> getOrdersForUser(String userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<Order> getOrdersForStore(String storeId) {
        return orderRepository.findByStoreIdOrderByCreatedAtDesc(storeId);
    }

    public List<Order> getOrdersForManager(String managerId, String storeId) {
        if (storeId != null && !storeId.isBlank()) {
            Store store = storeService.getStoreById(storeId);
            if (!store.getManagerId().equals(managerId)) {
                throw new SecurityException("Unauthorized: You do not manage this store.");
            }
            return orderRepository.findByStoreIdOrderByCreatedAtDesc(storeId);
        }
        List<String> storeIds = storeService.getStoresByManagerId(managerId)
                .stream()
                .map(Store::getId)
                .toList();
        if (storeIds.isEmpty()) {
            return List.of();
        }
        return orderRepository.findByStoreIdInOrderByCreatedAtDesc(storeIds);
    }

    @Transactional
    public Order updateOrderStatus(String id, OrderStatus status, String accessorId, String role) {
        return updateOrderStatus(id, status, accessorId, role, null);
    }

    @Transactional
    public Order updateOrderStatus(
            String id,
            OrderStatus status,
            String accessorId,
            String role,
            String pickupCode
    ) {
        Order order = getOrderById(id);
        Store store = storeService.getStoreById(order.getStoreId());

        if (order.isSelfPickup() && "DELIVERY_PARTNER".equals(role)) {
            throw new SecurityException("Pickup orders cannot be managed by a delivery partner.");
        }
        if (order.isSelfPickup() && status == OrderStatus.OUT_FOR_DELIVERY) {
            throw new IllegalArgumentException("Pickup orders cannot be marked out for delivery.");
        }

        // Access Validation based on role
        if ("USER".equals(role)) {
            if (!order.getUserId().equals(accessorId)) {
                throw new SecurityException("Unauthorized: You do not own this order.");
            }
            if (status != OrderStatus.CANCELLED) {
                throw new IllegalArgumentException("Customers can only cancel an order.");
            }
            if (order.getStatus() != OrderStatus.PLACED && order.getStatus() != OrderStatus.CONFIRMED) {
                throw new IllegalStateException("Orders can no longer be cancelled once packed.");
            }
        } else if ("STORE_MANAGER".equals(role) && !store.getManagerId().equals(accessorId)) {
            throw new SecurityException("Unauthorized: You do not manage the store for this order.");
        } else if ("DELIVERY_PARTNER".equals(role) && order.getDeliveryPartnerId() != null && !order.getDeliveryPartnerId().equals(accessorId)) {
            throw new SecurityException("Unauthorized: You are not the assigned delivery partner for this order.");
        }

        if (status == OrderStatus.CANCELLED) {
            if (order.getStatus() == OrderStatus.DELIVERED || order.getStatus() == OrderStatus.CANCELLED) {
                throw new IllegalStateException("Cannot cancel an already completed or cancelled order.");
            }
            restoreOrderStock(order);
            refundWalletOnCancel(order);
            order.setCancelledBy(accessorId);
            if (order.getPaymentStatus() == PaymentStatus.PAID) {
                order.setPaymentStatus(PaymentStatus.REFUNDED);
            }
        }

        if (order.isSelfPickup()
                && status == OrderStatus.DELIVERED
                && order.getPickupCode() != null
                && !order.getPickupCode().isBlank()
                && pickupCode != null
                && !pickupCode.isBlank()
                && !order.getPickupCode().equals(pickupCode.trim())) {
            throw new IllegalArgumentException("Invalid self-pickup verification code.");
        }

        order.setStatus(status);
        order.setUpdatedAt(Instant.now());
        Order savedOrder = orderRepository.save(order);

        // Triggers based on state transitions
        if (status == OrderStatus.READY_FOR_PICKUP && !savedOrder.isSelfPickup()) {
            deliveryService.createDeliveryRequest(savedOrder);
        }

        // Notify User in-app
        Map<String, Object> notificationData = new HashMap<>();
        notificationData.put("orderId", savedOrder.getId());
        
        String title = "Order Status Update";
        String message = "Your order status is now: " + status;
        NotificationType notifType = NotificationType.ORDER_PACKED;

        if (status == OrderStatus.CONFIRMED) {
            title = "Order Confirmed!";
            message = "Your order has been confirmed by " + store.getName();
        } else if (status == OrderStatus.PACKED) {
            title = "Order Packed!";
            message = "Your order is packed and getting ready for pickup.";
            notifType = NotificationType.ORDER_PACKED;
        } else if (status == OrderStatus.READY_FOR_PICKUP) {
            title = "Ready for Pickup!";
            message = savedOrder.isSelfPickup()
                    ? "Your order is ready for you to pick up from the store."
                    : "Your order is ready. Waiting for a delivery partner.";
        } else if (status == OrderStatus.OUT_FOR_DELIVERY) {
            title = "Out for Delivery!";
            message = "A delivery partner is bringing your order.";
            notifType = NotificationType.DELIVERY_ASSIGNED;
        } else if (status == OrderStatus.DELIVERED) {
            title = "Order Delivered!";
            message = "Your order has been successfully delivered. Enjoy!";
            notifType = NotificationType.ORDER_DELIVERED;
        } else if (status == OrderStatus.CANCELLED) {
            title = "Order Cancelled";
            message = "Order #" + (savedOrder.getId() != null && savedOrder.getId().length() > 6
                    ? savedOrder.getId().substring(savedOrder.getId().length() - 6)
                    : String.valueOf(savedOrder.getId())) + " has been cancelled.";
            notifType = NotificationType.STATUS_UPDATE;
        }

        String recipientId = ("CANCELLED".equals(status.name()) && "USER".equals(role))
                ? store.getManagerId()
                : savedOrder.getUserId();

        notificationService.sendNotification(
                recipientId,
                notifType,
                title,
                message,
                notificationData
        );

        // WebSocket emit to tracking rooms
        socketIOService.broadcastOrderStatusUpdate(savedOrder.getId(), status.name());

        return savedOrder;
    }

    @Transactional
    public Order substituteOrRemoveItem(
            String orderId,
            SubstituteOrderItemRequest request,
            String managerId
    ) {
        Order order = getOrderById(orderId);
        Store store = storeService.getStoreById(order.getStoreId());
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage the store for this order.");
        }
        if (order.getStatus() != OrderStatus.PLACED && order.getStatus() != OrderStatus.CONFIRMED) {
            throw new IllegalStateException("Items can only be updated while an order is PLACED or CONFIRMED.");
        }

        List<OrderItem> updatedItems = new ArrayList<>();
        OrderItem removedItem = null;
        for (OrderItem entry : order.getItems()) {
            if (removedItem == null && entry.getProductId().equals(request.getRemoveProductId())) {
                removedItem = entry;
            } else {
                updatedItems.add(entry);
            }
        }
        if (removedItem == null) {
            throw new IllegalArgumentException("Item not found on this order.");
        }

        final OrderItem itemToRestore = removedItem;
        productRepository.findById(itemToRestore.getProductId()).ifPresent(product -> {
            int currentStock = product.getStock() != null ? product.getStock() : 0;
            int restored = currentStock + itemToRestore.getQuantity();
            product.setStock(restored);
            if (restored > 0) {
                product.setIsAvailable(true);
            }
            productRepository.save(product);
        });

        StringBuilder noteBuilder = new StringBuilder();
        noteBuilder.append("Removed ").append(removedItem.getProductName());

        if (request.getReplacementProductId() != null && !request.getReplacementProductId().isBlank()) {
            Product replacement = productRepository.findById(request.getReplacementProductId().trim())
                    .orElseThrow(() -> new IllegalArgumentException("Replacement product not found."));
            if (!replacement.getStoreId().equals(store.getId())) {
                throw new IllegalArgumentException("Replacement product must belong to the same store.");
            }
            int qty = request.getReplacementQuantity() != null && request.getReplacementQuantity() > 0
                    ? request.getReplacementQuantity()
                    : removedItem.getQuantity();
            if (!Boolean.TRUE.equals(replacement.getIsAvailable()) || replacement.getStock() < qty) {
                throw new IllegalArgumentException("Replacement product has insufficient stock.");
            }
            replacement.setStock(replacement.getStock() - qty);
            if (replacement.getStock() == 0) {
                replacement.setIsAvailable(false);
            }
            productRepository.save(replacement);

            double unitPrice = replacement.getDiscountPrice() != null
                    ? replacement.getDiscountPrice()
                    : replacement.getPrice();
            updatedItems.add(OrderItem.builder()
                    .productId(replacement.getId())
                    .productName(replacement.getName())
                    .quantity(qty)
                    .price(unitPrice)
                    .total(Math.round(unitPrice * qty * 100.0) / 100.0)
                    .build());
            noteBuilder.append(" → Substituted with ").append(replacement.getName());
        }

        if (updatedItems.isEmpty()) {
            throw new IllegalStateException("At least one item must remain on the order; cancel the order if all items are unavailable.");
        }

        double newSubtotal = Math.round(updatedItems.stream().mapToDouble(OrderItem::getTotal).sum() * 100.0) / 100.0;
        double deliveryFee = order.getDeliveryFee() != null ? order.getDeliveryFee() : 0.0;
        double discount = order.getDiscountAmount() != null ? Math.min(newSubtotal, order.getDiscountAmount()) : 0.0;
        double walletUsed = order.getWalletAmountUsed() != null ? order.getWalletAmountUsed() : 0.0;
        double newTotal = Math.round(Math.max(0.0, newSubtotal + deliveryFee - discount - walletUsed) * 100.0) / 100.0;

        String note = request.getNote() != null && !request.getNote().isBlank()
                ? request.getNote().trim()
                : noteBuilder.toString();

        order.setItems(updatedItems);
        order.setSubtotal(newSubtotal);
        order.setDiscountAmount(discount);
        order.setTotal(newTotal);
        order.setSubstitutionNote(note);
        order.setUpdatedAt(Instant.now());
        Order savedOrder = orderRepository.save(order);

        Map<String, Object> notificationData = new HashMap<>();
        notificationData.put("orderId", savedOrder.getId());
        notificationService.sendNotification(
                savedOrder.getUserId(),
                NotificationType.STATUS_UPDATE,
                "Order Items Adjusted",
                store.getName() + " updated your order: " + note + ". New total: ₹" + newTotal,
                notificationData
        );
        socketIOService.broadcastOrderStatusUpdate(savedOrder.getId(), savedOrder.getStatus().name());
        return savedOrder;
    }

    private void refundWalletOnCancel(Order order) {
        if (userRepository == null || order.getWalletAmountUsed() == null || order.getWalletAmountUsed() <= 0 || order.getUserId() == null) {
            return;
        }
        userRepository.findById(order.getUserId()).ifPresent(user -> {
            double current = user.getWalletBalance() != null ? user.getWalletBalance() : 0.0;
            user.setWalletBalance(Math.round((current + order.getWalletAmountUsed()) * 100.0) / 100.0);
            userRepository.save(user);
        });
    }

    private void restoreOrderStock(Order order) {
        if (order.getItems() == null) {
            return;
        }
        for (OrderItem item : order.getItems()) {
            productRepository.findById(item.getProductId()).ifPresent(product -> {
                int currentStock = product.getStock() != null ? product.getStock() : 0;
                int restoredStock = currentStock + item.getQuantity();
                product.setStock(restoredStock);
                if (restoredStock > 0) {
                    product.setIsAvailable(true);
                }
                productRepository.save(product);
            });
        }
    }

    private boolean hasCompleteDeliveryAddress(Address address) {
        return address != null
                && address.getLine1() != null && !address.getLine1().isBlank()
                && address.getCity() != null && !address.getCity().isBlank()
                && address.getState() != null && !address.getState().isBlank()
                && address.getPincode() != null && !address.getPincode().isBlank();
    }
}
