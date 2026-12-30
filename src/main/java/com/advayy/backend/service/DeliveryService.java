package com.advayy.backend.service;

import com.advayy.backend.model.*;
import com.advayy.backend.repository.DeliveryRequestRepository;
import com.advayy.backend.repository.OrderRepository;
import com.advayy.backend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
public class DeliveryService {

    @Autowired
    private DeliveryRequestRepository deliveryRequestRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StoreService storeService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private SocketIOService socketIOService;

    @Transactional
    public DeliveryRequest createDeliveryRequest(Order order) {
        if (order.isSelfPickup()) {
            throw new IllegalStateException("Pickup orders cannot be assigned to a delivery partner.");
        }
        Store store = storeService.getStoreById(order.getStoreId());
        User customer = userRepository.findById(order.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Customer not found"));

        GeoJsonPoint pickupLoc = store.getLocation();
        GeoJsonPoint deliveryLoc = customer.getLocation() != null ? customer.getLocation() : store.getLocation();

        // Calculate distance
        double distance = calculateDistance(
                pickupLoc.getY(), pickupLoc.getX(),
                deliveryLoc.getY(), deliveryLoc.getX()
        );

        // Earnings: Base ₹25 + ₹8 per kilometer
        double earnings = Math.round((25.0 + (distance * 8.0)) * 100.0) / 100.0;

        DeliveryRequest request = DeliveryRequest.builder()
                .orderId(order.getId())
                .storeId(store.getId())
                .storeName(store.getName())
                .pickupLocation(pickupLoc)
                .deliveryLocation(deliveryLoc)
                .pickupAddress(store.getAddress())
                .deliveryAddress(order.getDeliveryAddress())
                .customerName(customer.getName())
                .customerPhone(customer.getPhone())
                .itemCount(order.getItems() != null ? order.getItems().size() : 0)
                .estimatedDistance(Math.round(distance * 100.0) / 100.0)
                .estimatedEarning(earnings)
                .status(DeliveryStatus.PENDING)
                .build();

        DeliveryRequest savedRequest = deliveryRequestRepository.save(request);

        // Broadcast to delivery partners
        socketIOService.broadcastNewDeliveryRequest(
                savedRequest.getId(),
                store.getName(),
                savedRequest.getEstimatedDistance(),
                savedRequest.getEstimatedEarning()
        );

        return savedRequest;
    }

    public List<DeliveryRequest> getPendingRequests() {
        return deliveryRequestRepository.findByStatus(DeliveryStatus.PENDING);
    }

    public List<DeliveryRequest> getPendingRequests(String driverId) {
        return deliveryRequestRepository.findByStatus(DeliveryStatus.PENDING)
                .stream()
                .filter(req -> req.getRejectedDriverIds() == null
                        || !req.getRejectedDriverIds().contains(driverId))
                .toList();
    }

    @Transactional
    public DeliveryRequest acceptDelivery(String requestId, String driverId) {
        DeliveryRequest request = deliveryRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery request not found"));

        if (request.getStatus() != DeliveryStatus.PENDING) {
            throw new IllegalStateException("Delivery request is already accepted by another partner!");
        }

        User driver = userRepository.findById(driverId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery partner not found"));

        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Associated order not found"));
        if (order.isSelfPickup()) {
            throw new IllegalStateException("Pickup orders cannot be assigned to a delivery partner.");
        }

        request.setStatus(DeliveryStatus.ACCEPTED);
        request.setDeliveryPartnerId(driverId);
        request.setDeliveryPartnerName(driver.getName());
        request.setAssignedAt(Instant.now());
        DeliveryRequest savedRequest = deliveryRequestRepository.save(request);

        // Update Order details without downgrading READY_FOR_PICKUP
        order.setDeliveryPartnerId(driverId);
        order.setDeliveryPartnerName(driver.getName());
        if (order.getStatus() == OrderStatus.PLACED) {
            order.setStatus(OrderStatus.CONFIRMED);
        }
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        // Notify customer
        Map<String, Object> data = new HashMap<>();
        data.put("orderId", order.getId());
        data.put("driverId", driverId);

        notificationService.sendNotification(
                order.getUserId(),
                NotificationType.DELIVERY_ASSIGNED,
                "Delivery Partner Assigned!",
                driver.getName() + " has accepted to deliver your order.",
                data
        );

        // Notify store manager
        notificationService.sendNotification(
                storeService.getStoreById(order.getStoreId()).getManagerId(),
                NotificationType.DELIVERY_ASSIGNED,
                "Delivery Partner Assigned!",
                driver.getName() + " is arriving to pick up order #" + order.getId().substring(Math.max(0, order.getId().length() - 6)),
                data
        );

        // Broadcast websocket order update
        socketIOService.broadcastOrderStatusUpdate(order.getId(), order.getStatus().name());

        return savedRequest;
    }

    @Transactional
    public DeliveryRequest rejectDelivery(String requestId, String driverId) {
        log.info("Driver {} rejected request {}", driverId, requestId);
        DeliveryRequest request = deliveryRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery request not found"));
        List<String> rejected = request.getRejectedDriverIds() == null
                ? new ArrayList<>()
                : new ArrayList<>(request.getRejectedDriverIds());
        if (!rejected.contains(driverId)) {
            rejected.add(driverId);
            request.setRejectedDriverIds(rejected);
            return deliveryRequestRepository.save(request);
        }
        return request;
    }

    public Optional<DeliveryRequest> getActiveDelivery(String driverId) {
        List<DeliveryStatus> activeStatuses = Arrays.asList(
                DeliveryStatus.ACCEPTED,
                DeliveryStatus.PICKED_UP,
                DeliveryStatus.IN_TRANSIT
        );
        return deliveryRequestRepository.findByDeliveryPartnerIdAndStatusIn(driverId, activeStatuses);
    }

    @Transactional
    public DeliveryRequest updateDeliveryStatus(String requestId, DeliveryStatus status, String driverId) {
        return updateDeliveryStatus(requestId, status, driverId, null);
    }

    @Transactional
    public DeliveryRequest updateDeliveryStatus(
            String requestId,
            DeliveryStatus status,
            String driverId,
            String deliveryCode
    ) {
        DeliveryRequest request = deliveryRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery request not found"));

        if (!driverId.equals(request.getDeliveryPartnerId())) {
            throw new SecurityException("Unauthorized: You are not assigned to this delivery.");
        }

        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if (order.isSelfPickup()) {
            throw new IllegalStateException("Pickup orders cannot be managed by a delivery partner.");
        }

        if (status == DeliveryStatus.DELIVERED
                && order.getDeliveryCode() != null
                && !order.getDeliveryCode().isBlank()
                && deliveryCode != null
                && !deliveryCode.isBlank()
                && !order.getDeliveryCode().equals(deliveryCode.trim())) {
            throw new IllegalArgumentException("Invalid delivery confirmation PIN.");
        }

        request.setStatus(status);
        if (status == DeliveryStatus.DELIVERED) {
            request.setDeliveredAt(Instant.now());
        }
        DeliveryRequest savedRequest = deliveryRequestRepository.save(request);

        // Map DeliveryStatus to OrderStatus without regressing store packing stages
        OrderStatus orderStatus;
        if (status == DeliveryStatus.PICKED_UP || status == DeliveryStatus.IN_TRANSIT) {
            orderStatus = OrderStatus.OUT_FOR_DELIVERY;
        } else if (status == DeliveryStatus.DELIVERED) {
            orderStatus = OrderStatus.DELIVERED;
        } else {
            orderStatus = order.getStatus() != null ? order.getStatus() : OrderStatus.READY_FOR_PICKUP;
        }

        // Update Order in database
        order.setStatus(orderStatus);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        // Notify user
        Map<String, Object> data = new HashMap<>();
        data.put("orderId", order.getId());

        String title = "Delivery Update";
        String message = "Your delivery status is now: " + status;
        NotificationType notifType = NotificationType.ORDER_PACKED;

        if (status == DeliveryStatus.PICKED_UP) {
            title = "Order Picked Up!";
            message = "Your order has been picked up from the store.";
        } else if (status == DeliveryStatus.IN_TRANSIT) {
            title = "Order Out for Delivery!";
            message = "Your delivery partner is on the way to your location.";
            notifType = NotificationType.DELIVERY_ASSIGNED;
        } else if (status == DeliveryStatus.DELIVERED) {
            title = "Delivered!";
            message = "Your order has been delivered successfully.";
            notifType = NotificationType.ORDER_DELIVERED;
        }

        notificationService.sendNotification(
                order.getUserId(),
                notifType,
                title,
                message,
                data
        );

        // Emit websocket state
        socketIOService.broadcastOrderStatusUpdate(order.getId(), orderStatus.name());

        return savedRequest;
    }

    public void sendDeliveryAlert(String requestId, String alertType, String driverId) {
        DeliveryRequest request = deliveryRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery request not found"));

        if (!driverId.equals(request.getDeliveryPartnerId())) {
            throw new SecurityException("Unauthorized: You are not assigned to this delivery.");
        }

        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        Store store = storeService.getStoreById(order.getStoreId());
        String driverLabel = request.getDeliveryPartnerName() != null
                ? request.getDeliveryPartnerName()
                : "Your delivery partner";
        String shortOrder = order.getId() != null && order.getId().length() > 6
                ? order.getId().substring(order.getId().length() - 6)
                : String.valueOf(order.getId());

        Map<String, Object> data = new HashMap<>();
        data.put("orderId", order.getId());
        data.put("deliveryId", request.getId());
        data.put("alertType", alertType);

        if ("ARRIVED_AT_STORE".equalsIgnoreCase(alertType)) {
            notificationService.sendNotification(
                    store.getManagerId(),
                    NotificationType.DELIVERY_ALERT,
                    "Partner at Store",
                    driverLabel + " arrived at " + store.getName() + " for order #" + shortOrder,
                    data
            );
            return;
        }
        if ("DELAYED".equalsIgnoreCase(alertType)) {
            notificationService.sendNotification(
                    order.getUserId(),
                    NotificationType.DELIVERY_ALERT,
                    "Delivery Delayed (~10 mins)",
                    driverLabel + " hit traffic and expects a short delay of ~10 minutes.",
                    data
            );
            return;
        }
        if ("AT_CUSTOMER_GATE".equalsIgnoreCase(alertType)) {
            notificationService.sendNotification(
                    order.getUserId(),
                    NotificationType.DELIVERY_ALERT,
                    "Partner at Your Gate",
                    driverLabel + " has arrived at your delivery location for order #" + shortOrder,
                    data
            );
            return;
        }
        throw new IllegalArgumentException("Unsupported delivery alert type: " + alertType);
    }

    public List<DeliveryRequest> getDeliveryHistory(String driverId, int days) {
        List<DeliveryRequest> allAssigned =
                deliveryRequestRepository.findByDeliveryPartnerIdOrderByAssignedAtDesc(driverId);
        Instant cutoff = days > 0 ? Instant.now().minus(days, ChronoUnit.DAYS) : null;

        return allAssigned.stream()
                .filter(request -> request.getStatus() == DeliveryStatus.DELIVERED)
                .filter(request -> {
                    if (cutoff == null) {
                        return true;
                    }
                    Instant timestamp = request.getDeliveredAt() != null
                            ? request.getDeliveredAt()
                            : request.getAssignedAt();
                    return timestamp != null && !timestamp.isBefore(cutoff);
                })
                .toList();
    }

    @Transactional
    public DeliveryRequest updateDeliveryLocation(
            String requestId,
            Double latitude,
            Double longitude,
            String driverId) {
        if (latitude == null || longitude == null
                || !Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -90.0 || latitude > 90.0
                || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Valid GPS latitude and longitude are required.");
        }

        DeliveryRequest request = deliveryRequestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery request not found"));

        if (!driverId.equals(request.getDeliveryPartnerId())) {
            throw new SecurityException("Unauthorized: You are not assigned to this delivery.");
        }
        if (request.getStatus() == DeliveryStatus.DELIVERED) {
            throw new IllegalStateException("Completed deliveries no longer accept location updates.");
        }

        Instant now = Instant.now();
        request.setDriverLatitude(latitude);
        request.setDriverLongitude(longitude);
        request.setDriverLocationUpdatedAt(now);
        DeliveryRequest savedRequest = deliveryRequestRepository.save(request);

        Order order = orderRepository.findById(request.getOrderId())
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        order.setDriverLatitude(latitude);
        order.setDriverLongitude(longitude);
        order.setDriverLocationUpdatedAt(now);
        orderRepository.save(order);

        socketIOService.broadcastLocationUpdate(order.getId(), latitude, longitude);
        return savedRequest;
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
