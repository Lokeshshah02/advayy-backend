package com.advayy.backend.controller;

import com.advayy.backend.dto.request.StoreRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.dto.response.ManagerAnalyticsResponse;
import com.advayy.backend.dto.response.NearbyStoreResponse;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.StoreService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/stores")
public class StoreController {

    @Autowired
    private StoreService storeService;

    @Autowired
    private AuthService authService;

    @GetMapping("/nearby")
    public ResponseEntity<?> getNearbyStores(
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam(defaultValue = "5.0") Double radius) {
        try {
            List<NearbyStoreResponse> stores = storeService.getNearbyStores(latitude, longitude, radius)
                    .stream()
                    .map(NearbyStoreResponse::from)
                    .toList();
            return ResponseEntity.ok(new ApiResponse(true, "Nearby stores loaded successfully!", stores));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getStoreById(@PathVariable String id) {
        try {
            Store store = storeService.getStoreById(id);
            return ResponseEntity.ok(new ApiResponse(true, "Store loaded successfully!", store));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> createStore(@Valid @RequestBody StoreRequest storeRequest) {
        try {
            User currentManager = authService.getCurrentUser();
            Store store = storeService.createStore(storeRequest, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Store registered successfully!", store));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> updateStore(
            @PathVariable String id,
            @Valid @RequestBody StoreRequest storeRequest) {
        try {
            User currentManager = authService.getCurrentUser();
            Store store = storeService.updateStore(id, storeRequest, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Store updated successfully!", store));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/toggle")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> toggleStoreStatus(@PathVariable String id) {
        try {
            User currentManager = authService.getCurrentUser();
            Store store = storeService.toggleStoreStatus(id, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Store status toggled successfully!", store));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/pause")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> pauseStore(
            @PathVariable String id,
            @RequestParam(defaultValue = "30") int minutes) {
        try {
            User currentManager = authService.getCurrentUser();
            Store store = storeService.pauseStore(id, minutes, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Store break status updated!", store));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/manager")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> getManagerStore() {
        try {
            User currentManager = authService.getCurrentUser();
            Optional<Store> store = storeService.getStoreByManagerId(currentManager.getId());
            if (store.isPresent()) {
                return ResponseEntity.ok(new ApiResponse(true, "Manager store loaded!", store.get()));
            } else {
                return ResponseEntity.ok(new ApiResponse(true, "No store registered for this manager yet.", null));
            }
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/manager/all")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> getManagerStores() {
        try {
            User currentManager = authService.getCurrentUser();
            List<Store> stores = storeService.getStoresByManagerId(currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Manager stores loaded!", stores));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/manager/analytics")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> getManagerAnalytics(
            @RequestParam(defaultValue = "0") int days) {
        try {
            User currentManager = authService.getCurrentUser();
            ManagerAnalyticsResponse analytics = storeService.getManagerAnalytics(currentManager.getId(), days);
            return ResponseEntity.ok(new ApiResponse(true, "Manager analytics loaded!", analytics));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> deleteStore(@PathVariable String id) {
        try {
            User currentManager = authService.getCurrentUser();
            storeService.deleteStore(id, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Store deleted successfully!"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }
}
