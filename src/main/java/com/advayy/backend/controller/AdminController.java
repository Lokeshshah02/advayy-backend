package com.advayy.backend.controller;

import com.advayy.backend.dto.request.AdminOrderStatusRequest;
import com.advayy.backend.dto.request.AdminProductUpdateRequest;
import com.advayy.backend.dto.request.AdminStoreStatusRequest;
import com.advayy.backend.dto.request.AdminUserRoleRequest;
import com.advayy.backend.dto.request.UpdateComplaintStatusRequest;
import com.advayy.backend.dto.request.UpdateRiderBookingStatusRequest;
import com.advayy.backend.dto.response.AdminDashboardResponse;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.model.ComplaintPriority;
import com.advayy.backend.model.ComplaintStatus;
import com.advayy.backend.model.DeliveryStatus;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.Order;
import com.advayy.backend.model.OrderStatus;
import com.advayy.backend.model.PaymentMethod;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.RiderBookingStatus;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.service.AdminService;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.HelpService;
import com.advayy.backend.service.RiderBookingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private AuthService authService;

    @Autowired
    private HelpService helpService;

    @Autowired(required = false)
    private RiderBookingService riderBookingService;

    @GetMapping("/dashboard")
    public ResponseEntity<?> getDashboardMetrics() {
        AdminDashboardResponse metrics = adminService.getDashboardMetrics();
        return ResponseEntity.ok(new ApiResponse(true, "Admin dashboard metrics loaded!", metrics));
    }

    @GetMapping("/users")
    public ResponseEntity<?> getAllUsers(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(new ApiResponse(true, "Users loaded successfully!", adminService.getAllUsers(role, q)));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<?> updateUserRole(
            @PathVariable String id,
            @Valid @RequestBody AdminUserRoleRequest request) {
        try {
            User admin = authService.getCurrentUser();
            return ResponseEntity.ok(new ApiResponse(
                    true,
                    "User role updated successfully!",
                    adminService.updateUserRole(id, request.getRole(), admin)));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(
            @PathVariable String id,
            @RequestParam(required = false) String reason) {
        try {
            User admin = authService.getCurrentUser();
            adminService.deleteUserByAdmin(id, reason, admin);
            return ResponseEntity.ok(new ApiResponse(true, "User archived and removed successfully!"));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/deleted-profiles")
    public ResponseEntity<?> getDeletedProfiles(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Deleted profiles loaded successfully!",
                adminService.getDeletedProfiles(q)));
    }

    @GetMapping("/orders")
    public ResponseEntity<?> getAllOrders(
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Orders loaded successfully!",
                adminService.getAllOrders(outcome, status, paymentMethod, q)));
    }

    @PatchMapping("/orders/{id}/status")
    public ResponseEntity<?> updateOrderStatus(
            @PathVariable String id,
            @Valid @RequestBody AdminOrderStatusRequest request) {
        try {
            User admin = authService.getCurrentUser();
            Order updated = adminService.updateOrderStatusByAdmin(id, request.getStatus(), admin);
            return ResponseEntity.ok(new ApiResponse(true, "Order status updated successfully!", updated));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/stores")
    public ResponseEntity<?> getAllStores(@RequestParam(required = false) String q) {
        return ResponseEntity.ok(new ApiResponse(true, "Stores loaded successfully!", adminService.getAllStores(q)));
    }

    @PatchMapping("/stores/{id}/status")
    public ResponseEntity<?> updateStoreStatus(
            @PathVariable String id,
            @RequestBody AdminStoreStatusRequest request) {
        try {
            User admin = authService.getCurrentUser();
            Store updated = adminService.updateStoreStatusByAdmin(id, request);
            adminService.logAdminAction(
                    admin,
                    "UPDATE_STORE",
                    "STORE",
                    id,
                    "Updated store " + updated.getName()
                            + (request.getVerified() != null ? " verified=" + request.getVerified() : "")
                            + (request.getOpen() != null ? " open=" + request.getOpen() : ""));
            return ResponseEntity.ok(new ApiResponse(true, "Store status updated successfully!", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<?> getAuditLogs() {
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Audit logs loaded!",
                adminService.getAuditLogs()));
    }

    @DeleteMapping("/stores/{id}")
    public ResponseEntity<?> deleteStore(@PathVariable String id) {
        try {
            adminService.deleteStoreByAdmin(id);
            return ResponseEntity.ok(new ApiResponse(true, "Store and catalog removed successfully!"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/products")
    public ResponseEntity<?> getAllProducts(
            @RequestParam(required = false) String filter,
            @RequestParam(required = false) String storeId,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Products loaded successfully!",
                adminService.getAllProducts(filter, storeId, q)));
    }

    @PatchMapping("/products/{id}")
    public ResponseEntity<?> updateProduct(
            @PathVariable String id,
            @RequestBody AdminProductUpdateRequest request) {
        try {
            Product updated = adminService.updateProductByAdmin(id, request);
            return ResponseEntity.ok(new ApiResponse(true, "Product updated successfully!", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable String id) {
        try {
            adminService.deleteProductByAdmin(id);
            return ResponseEntity.ok(new ApiResponse(true, "Product deleted successfully!"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/deliveries")
    public ResponseEntity<?> getAllDeliveries(@RequestParam(required = false) DeliveryStatus status) {
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Deliveries loaded successfully!",
                adminService.getAllDeliveries(status)));
    }

    @GetMapping("/complaints")
    public ResponseEntity<?> getAllComplaints(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) ComplaintPriority priority,
            @RequestParam(required = false) UserRole role) {
        List<HelpComplaint> complaints = helpService.getAllComplaints(status, priority, role);
        return ResponseEntity.ok(new ApiResponse(true, "Complaints loaded successfully!", complaints));
    }

    @PatchMapping("/complaints/{id}")
    public ResponseEntity<?> updateComplaintStatus(
            @PathVariable String id,
            @RequestBody UpdateComplaintStatusRequest request) {
        try {
            User admin = authService.getCurrentUser();
            HelpComplaint updated = helpService.updateComplaintStatus(id, request, admin);
            return ResponseEntity.ok(new ApiResponse(true, "Complaint updated successfully!", updated));
        } catch (IllegalArgumentException | SecurityException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/rider-bookings")
    public ResponseEntity<?> getAllRiderBookings(
            @RequestParam(required = false) RiderBookingStatus status,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Hourly rider bookings loaded successfully!",
                adminService.getAllRiderBookings(status, q)));
    }

    @PatchMapping("/rider-bookings/{id}/status")
    public ResponseEntity<?> updateRiderBookingStatus(
            @PathVariable String id,
            @RequestBody UpdateRiderBookingStatusRequest request) {
        try {
            if (riderBookingService == null) {
                throw new IllegalStateException("Rider booking service is unavailable.");
            }
            User admin = authService.getCurrentUser();
            RiderBooking updated = riderBookingService.updateStatus(
                    id,
                    request.getStatus(),
                    request.getCheckInCode(),
                    admin);
            return ResponseEntity.ok(new ApiResponse(true, "Hourly booking status updated!", updated));
        } catch (IllegalArgumentException | IllegalStateException | SecurityException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse> handleValidationError(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse("Invalid request.");
        return ResponseEntity.badRequest().body(new ApiResponse(false, message));
    }
}
