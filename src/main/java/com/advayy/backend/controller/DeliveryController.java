package com.advayy.backend.controller;

import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.dto.response.DeliveryHistoryResponse;
import com.advayy.backend.dto.response.DeliveryResponse;
import com.advayy.backend.model.DeliveryRequest;
import com.advayy.backend.model.DeliveryStatus;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.DeliveryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/deliveries")
@PreAuthorize("hasRole('DELIVERY_PARTNER')")
public class DeliveryController {

    @Autowired
    private DeliveryService deliveryService;

    @Autowired
    private AuthService authService;

    @GetMapping("/requests")
    public ResponseEntity<?> getPendingRequests() {
        try {
            User driver = authService.getCurrentUser();
            List<DeliveryRequest> requests = deliveryService.getPendingRequests(driver.getId());
            List<DeliveryResponse> responses = requests.stream()
                    .map(this::mapToDeliveryResponse)
                    .collect(Collectors.toList());
            return ResponseEntity.ok(new ApiResponse(true, "Pending delivery requests loaded!", responses));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<?> acceptDelivery(@PathVariable String id) {
        try {
            User driver = authService.getCurrentUser();
            DeliveryRequest request = deliveryService.acceptDelivery(id, driver.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Delivery accepted!", mapToDeliveryResponse(request)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<?> rejectDelivery(@PathVariable String id) {
        try {
            User driver = authService.getCurrentUser();
            DeliveryRequest request = deliveryService.rejectDelivery(id, driver.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Delivery rejected successfully!", mapToDeliveryResponse(request)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/active")
    public ResponseEntity<?> getActiveDelivery() {
        try {
            User driver = authService.getCurrentUser();
            Optional<DeliveryRequest> request = deliveryService.getActiveDelivery(driver.getId());
            if (request.isPresent()) {
                return ResponseEntity.ok(new ApiResponse(true, "Active delivery request found!", mapToDeliveryResponse(request.get())));
            } else {
                return ResponseEntity.ok(new ApiResponse(true, "No active delivery assigned.", null));
            }
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateDeliveryStatus(
            @PathVariable String id,
            @RequestParam DeliveryStatus status,
            @RequestParam(required = false) String deliveryCode) {
        try {
            User driver = authService.getCurrentUser();
            DeliveryRequest request = deliveryService.updateDeliveryStatus(id, status, driver.getId(), deliveryCode);
            return ResponseEntity.ok(new ApiResponse(true, "Delivery status updated!", mapToDeliveryResponse(request)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/{id}/alert")
    public ResponseEntity<?> sendDeliveryAlert(
            @PathVariable String id,
            @RequestParam String alertType) {
        try {
            User driver = authService.getCurrentUser();
            deliveryService.sendDeliveryAlert(id, alertType, driver.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Delivery alert sent!"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/history")
    public ResponseEntity<?> getDeliveryHistory(@RequestParam(defaultValue = "0") int days) {
        try {
            User driver = authService.getCurrentUser();
            List<DeliveryResponse> trips = deliveryService.getDeliveryHistory(driver.getId(), days)
                    .stream()
                    .map(this::mapToDeliveryResponse)
                    .collect(Collectors.toList());

            double totalEarnings = trips.stream().mapToDouble(DeliveryResponse::getEstimatedEarning).sum();
            double totalDistanceKm = trips.stream().mapToDouble(DeliveryResponse::getEstimatedDistance).sum();

            DeliveryHistoryResponse history = DeliveryHistoryResponse.builder()
                    .totalDeliveries(trips.size())
                    .totalEarnings(Math.round(totalEarnings * 100.0) / 100.0)
                    .totalDistanceKm(Math.round(totalDistanceKm * 100.0) / 100.0)
                    .trips(trips)
                    .build();

            return ResponseEntity.ok(new ApiResponse(true, "Delivery history loaded!", history));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/location")
    public ResponseEntity<?> updateDeliveryLocation(
            @PathVariable String id,
            @RequestBody Map<String, Double> payload) {
        try {
            User driver = authService.getCurrentUser();
            Double latitude = payload != null ? payload.get("latitude") : null;
            Double longitude = payload != null ? payload.get("longitude") : null;
            DeliveryRequest updated = deliveryService.updateDeliveryLocation(id, latitude, longitude, driver.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Live location updated!", mapToDeliveryResponse(updated)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    private DeliveryResponse mapToDeliveryResponse(DeliveryRequest request) {
        return DeliveryResponse.builder()
                .id(request.getId())
                .orderId(request.getOrderId())
                .storeId(request.getStoreId())
                .storeName(request.getStoreName())
                .pickupLatitude(request.getPickupLocation().getY())
                .pickupLongitude(request.getPickupLocation().getX())
                .deliveryLatitude(request.getDeliveryLocation().getY())
                .deliveryLongitude(request.getDeliveryLocation().getX())
                .pickupAddress(request.getPickupAddress())
                .deliveryAddress(request.getDeliveryAddress())
                .customerName(request.getCustomerName())
                .customerPhone(request.getCustomerPhone())
                .deliveryPartnerName(request.getDeliveryPartnerName())
                .itemCount(request.getItemCount())
                .estimatedDistance(request.getEstimatedDistance())
                .estimatedEarning(request.getEstimatedEarning())
                .status(request.getStatus().name())
                .assignedAt(request.getAssignedAt())
                .deliveredAt(request.getDeliveredAt())
                .driverLatitude(request.getDriverLatitude())
                .driverLongitude(request.getDriverLongitude())
                .driverLocationUpdatedAt(request.getDriverLocationUpdatedAt())
                .build();
    }
}
