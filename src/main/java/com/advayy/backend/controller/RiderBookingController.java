package com.advayy.backend.controller;

import com.advayy.backend.dto.request.CreateRiderBookingRequest;
import com.advayy.backend.dto.request.ExtendRiderBookingRequest;
import com.advayy.backend.dto.request.UpdateRiderBookingStatusRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.model.RiderBooking;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.RiderBookingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rider-bookings")
public class RiderBookingController {

    @Autowired
    private RiderBookingService riderBookingService;

    @Autowired
    private AuthService authService;

    @PostMapping
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> createBooking(@Valid @RequestBody CreateRiderBookingRequest request) {
        try {
            User manager = authService.getCurrentUser();
            RiderBooking created = riderBookingService.createBooking(request, manager);
            return ResponseEntity.ok(new ApiResponse(true, "Hourly rider booking created!", created));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/manager")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> getManagerBookings() {
        User manager = authService.getCurrentUser();
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Store rider bookings loaded!",
                riderBookingService.getManagerBookings(manager.getId())));
    }

    @GetMapping("/available")
    @PreAuthorize("hasRole('DELIVERY_PARTNER')")
    public ResponseEntity<?> getAvailableBookings() {
        User driver = authService.getCurrentUser();
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Available hourly shifts loaded!",
                riderBookingService.getAvailableBookingsForDriver(driver.getId())));
    }

    @GetMapping("/driver")
    @PreAuthorize("hasRole('DELIVERY_PARTNER')")
    public ResponseEntity<?> getDriverBookings() {
        User driver = authService.getCurrentUser();
        return ResponseEntity.ok(new ApiResponse(
                true,
                "Driver hourly shifts loaded!",
                riderBookingService.getDriverBookings(driver.getId())));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('DELIVERY_PARTNER')")
    public ResponseEntity<?> acceptBooking(@PathVariable String id) {
        try {
            User driver = authService.getCurrentUser();
            RiderBooking accepted = riderBookingService.acceptBooking(id, driver);
            return ResponseEntity.ok(new ApiResponse(true, "Hourly shift accepted!", accepted));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('DELIVERY_PARTNER')")
    public ResponseEntity<?> rejectBooking(@PathVariable String id) {
        try {
            User driver = authService.getCurrentUser();
            riderBookingService.rejectBooking(id, driver);
            return ResponseEntity.ok(new ApiResponse(true, "Hourly shift skipped."));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/extend")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> extendBooking(
            @PathVariable String id,
            @Valid @RequestBody ExtendRiderBookingRequest request) {
        try {
            User manager = authService.getCurrentUser();
            RiderBooking updated = riderBookingService.extendBooking(id, request.getExtraHours(), manager);
            return ResponseEntity.ok(new ApiResponse(true, "Hourly shift extended!", updated));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/dispatch-count")
    @PreAuthorize("hasAnyRole('STORE_MANAGER', 'DELIVERY_PARTNER', 'ADMIN')")
    public ResponseEntity<?> updateBulkDispatchCount(
            @PathVariable String id,
            @RequestBody UpdateRiderBookingStatusRequest request) {
        try {
            User actor = authService.getCurrentUser();
            int count = request.getBulkOrdersDispatched() != null ? request.getBulkOrdersDispatched() : 0;
            RiderBooking updated = riderBookingService.incrementBulkDispatchCount(id, count, actor);
            return ResponseEntity.ok(new ApiResponse(true, "Bulk order count updated!", updated));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('STORE_MANAGER', 'DELIVERY_PARTNER', 'ADMIN')")
    public ResponseEntity<?> updateStatus(
            @PathVariable String id,
            @RequestBody UpdateRiderBookingStatusRequest request) {
        try {
            User actor = authService.getCurrentUser();
            RiderBooking updated = riderBookingService.updateStatus(
                    id,
                    request.getStatus(),
                    request.getCheckInCode(),
                    actor);
            return ResponseEntity.ok(new ApiResponse(true, "Hourly shift status updated!", updated));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException | IllegalStateException ex) {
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
