package com.advayy.backend.service;

import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.repository.OrderRepository;
import com.corundumstudio.socketio.AckRequest;
import com.corundumstudio.socketio.SocketIOClient;
import com.corundumstudio.socketio.SocketIOServer;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class SocketIOService {

    @Autowired
    private SocketIOServer server;

    @Autowired
    @Lazy
    private OrderRepository orderRepository;

    @Autowired
    @Lazy
    private OrderService orderService;

    // Map to keep track of active client sockets by userId
    private final Map<String, SocketIOClient> clientMap = new ConcurrentHashMap<>();

    private final ScheduledExecutorService executorService = Executors.newScheduledThreadPool(2);

    @PostConstruct
    public void init() {
        // 1. Connection Event
        server.addConnectListener(client -> {
            Map<String, List<String>> params = client.getHandshakeData().getUrlParams();
            List<String> userIds = params.get("userId");
            List<String> roles = params.get("role");

            if (userIds != null && !userIds.isEmpty()) {
                String userId = userIds.get(0);
                clientMap.put(userId, client);
                client.set("userId", userId);
                
                // Join personal room
                client.joinRoom("user:" + userId);
                log.info("Client connected - userId: {}, sessionId: {}", userId, client.getSessionId());

                if (roles != null && !roles.isEmpty()) {
                    String role = roles.get(0);
                    client.set("role", role);
                    if ("DELIVERY_PARTNER".equals(role)) {
                        client.joinRoom("role:DELIVERY_PARTNERS");
                        log.info("Delivery Partner socket joined general dispatch room.");
                    }
                }
            } else {
                log.warn("Connection attempt without userId query parameter.");
            }
        });

        // 2. Disconnection Event
        server.addDisconnectListener(client -> {
            String userId = client.get("userId");
            if (userId != null) {
                clientMap.remove(userId);
                log.info("Client disconnected - userId: {}, sessionId: {}", userId, client.getSessionId());
            }
        });

        // 3. Custom Event: Join Order Room
        server.addEventListener("join_order", JoinOrderPayload.class, (client, data, ackRequest) -> {
            if (data != null && data.getOrderId() != null) {
                client.joinRoom("order:" + data.getOrderId());
                log.info("Socket client joined room order:{}", data.getOrderId());
            }
        });

        // 4. Custom Event: Update Location from Driver
        server.addEventListener("update_location", UpdateLocationPayload.class, (client, data, ackRequest) -> {
            if (data != null && data.getOrderId() != null) {
                log.info("Realtime GPS coordinates update from driver for order: {} -> Lat: {}, Lon: {}",
                        data.getOrderId(), data.getLatitude(), data.getLongitude());

                // Broadcast location_changed to order room
                broadcastLocationUpdate(data.getOrderId(), data.getLatitude(), data.getLongitude());
            }
        });
    }

    public void broadcastOrderStatusUpdate(String orderId, String status) {
        log.info("WebSocket emit order_status_changed: orderId={}, status={}", orderId, status);
        
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderId", orderId);
        payload.put("status", status);
        payload.put("updatedAt", System.currentTimeMillis());

        server.getRoomOperations("order:" + orderId).sendEvent("order_status_changed", payload);

        // If order becomes OUT_FOR_DELIVERY, trigger the GPS movement simulator
        if (OrderStatus.OUT_FOR_DELIVERY.name().equals(status)) {
            triggerLiveLocationSimulation(orderId);
        }
    }

    public void broadcastNewDeliveryRequest(String requestId, String storeName, Double distance, Double earning) {
        log.info("WebSocket emit new_delivery_request: id={}, store={}, dist={}km, earn=₹{}",
                requestId, storeName, distance, earning);

        Map<String, Object> payload = new HashMap<>();
        payload.put("deliveryRequestId", requestId);
        payload.put("storeName", storeName);
        payload.put("estimatedDistance", distance);
        payload.put("estimatedEarning", earning);

        server.getRoomOperations("role:DELIVERY_PARTNERS").sendEvent("new_delivery_request", payload);
    }

    public void broadcastLocationUpdate(String orderId, Double latitude, Double longitude) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderId", orderId);
        payload.put("latitude", latitude);
        payload.put("longitude", longitude);
        payload.put("timestamp", System.currentTimeMillis());

        server.getRoomOperations("order:" + orderId).sendEvent("location_changed", payload);
    }

    // Driver live coordinate movement simulator
    private void triggerLiveLocationSimulation(String orderId) {
        executorService.submit(() -> {
            try {
                // Wait a couple seconds before starting simulation
                TimeUnit.SECONDS.sleep(3);
                
                log.info("Starting live GPS simulator for order: {}", orderId);
                
                // Simulate coordinate movement from store (ORR, Bangalore) to Customer (Green Glen)
                double startLat = 12.92984; // Store Latitude
                double startLon = 77.68045; // Store Longitude
                double endLat = 12.92792;   // User Latitude
                double endLon = 77.67812;   // User Longitude
                
                int totalSteps = 15;
                
                for (int i = 0; i <= totalSteps; i++) {
                    double fraction = (double) i / totalSteps;
                    double currentLat = startLat + (endLat - startLat) * fraction;
                    double currentLon = startLon + (endLon - startLon) * fraction;
                    
                    broadcastLocationUpdate(orderId, currentLat, currentLon);
                    log.debug("Simulated GPS step {}/{} for order {}: lat={}, lon={}", i, totalSteps, orderId, currentLat, currentLon);
                    
                    TimeUnit.SECONDS.sleep(4);
                }
                
                log.info("Simulation completed for order: {}. Auto-delivering order.", orderId);
                
                // Mark delivered automatically on final step
                com.advayy.backend.model.Order order = orderRepository.findById(orderId).orElse(null);
                if (order != null && order.getStatus() == OrderStatus.OUT_FOR_DELIVERY) {
                    orderService.updateOrderStatus(orderId, OrderStatus.DELIVERED, order.getDeliveryPartnerId(), "DELIVERY_PARTNER");
                }
                
            } catch (InterruptedException e) {
                log.error("GPS simulation thread interrupted", e);
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.error("Error in GPS simulator", e);
            }
        });
    }

    // Data structures for parsing websocket event payloads
    @Data
    public static class JoinOrderPayload {
        private String orderId;
    }

    @Data
    public static class UpdateLocationPayload {
        private String orderId;
        private Double latitude;
        private Double longitude;
    }
}
