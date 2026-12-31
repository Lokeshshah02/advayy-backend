package com.advayy.backend.controller;

import com.advayy.backend.dto.request.OrderRequest;
import com.advayy.backend.dto.request.SubstituteOrderItemRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.User;
import com.advayy.backend.security.UserPrincipal;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Autowired
    private OrderService orderService;

    @Autowired
    private AuthService authService;

    @PostMapping
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<?> placeOrder(@Valid @RequestBody OrderRequest orderRequest) {
        try {
            User currentUser = authService.getCurrentUser();
            Order order = orderService.placeOrder(orderRequest, currentUser.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Order placed successfully!", order));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getOrderById(@PathVariable String id) {
        try {
            Order order = orderService.getOrderById(id);
            return ResponseEntity.ok(new ApiResponse(true, "Order retrieved successfully!", order));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/user")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<?> getUserOrders() {
        try {
            User currentUser = authService.getCurrentUser();
            List<Order> orders = orderService.getOrdersForUser(currentUser.getId());
            return ResponseEntity.ok(new ApiResponse(true, "User order history loaded!", orders));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/store")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> getStoreOrders(@RequestParam(required = false) String storeId) {
        try {
            User currentManager = authService.getCurrentUser();
            List<Order> orders = orderService.getOrdersForManager(currentManager.getId(), storeId);
            return ResponseEntity.ok(new ApiResponse(true, "Store orders loaded successfully!", orders));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('USER', 'STORE_MANAGER', 'DELIVERY_PARTNER')")
    public ResponseEntity<?> updateOrderStatus(
            @PathVariable String id,
            @RequestParam OrderStatus status,
            @RequestParam(required = false) String pickupCode,
            @AuthenticationPrincipal UserPrincipal principal) {
        try {
            // Extracts role name from principal ROLE_STORE_MANAGER -> STORE_MANAGER
            String role = principal.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
            Order order = orderService.updateOrderStatus(id, status, principal.getId(), role, pickupCode);
            return ResponseEntity.ok(new ApiResponse(true, "Order status updated successfully!", order));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/substitute")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> substituteOrderItem(
            @PathVariable String id,
            @Valid @RequestBody SubstituteOrderItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        try {
            Order order = orderService.substituteOrRemoveItem(id, request, principal.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Order items updated!", order));
        } catch (IllegalArgumentException | IllegalStateException | SecurityException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }
}
