package com.advayy.backend.service;

import com.advayy.backend.dto.request.OrderRequest;
import com.advayy.backend.model.*;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.ProductRepository;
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
        double grandTotal = subtotal + deliveryFee;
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
