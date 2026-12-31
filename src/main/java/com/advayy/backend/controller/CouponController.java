package com.advayy.backend.controller;

import com.advayy.backend.dto.request.PromoCouponRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.model.PromoCoupon;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.PromoCouponService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    @Autowired
    private PromoCouponService promoCouponService;

    @Autowired
    private AuthService authService;

    @GetMapping("/active")
    public ResponseEntity<?> getActiveCoupons(@RequestParam(required = false) String storeId) {
        List<PromoCoupon> coupons = promoCouponService.getActiveCoupons(storeId);
        return ResponseEntity.ok(new ApiResponse(true, "Active coupons loaded!", coupons));
    }

    @GetMapping("/validate")
    public ResponseEntity<?> validateCoupon(
            @RequestParam String code,
            @RequestParam(required = false) String storeId,
            @RequestParam(defaultValue = "0") Double subtotal) {
        try {
            Map<String, Object> result = promoCouponService.validateCoupon(code, storeId, subtotal);
            return ResponseEntity.ok(new ApiResponse(true, "Coupon applied!", result));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAllCoupons() {
        return ResponseEntity.ok(new ApiResponse(true, "Coupons loaded!", promoCouponService.getAllCoupons()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STORE_MANAGER')")
    public ResponseEntity<?> createCoupon(@Valid @RequestBody PromoCouponRequest request) {
        try {
            User actor = authService.getCurrentUser();
            PromoCoupon created = promoCouponService.createCoupon(request, actor);
            return ResponseEntity.ok(new ApiResponse(true, "Promo coupon created!", created));
        } catch (IllegalArgumentException | SecurityException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/toggle")
    @PreAuthorize("hasAnyRole('ADMIN', 'STORE_MANAGER')")
    public ResponseEntity<?> toggleCoupon(@PathVariable String id) {
        try {
            User actor = authService.getCurrentUser();
            PromoCoupon updated = promoCouponService.toggleCoupon(id, actor);
            return ResponseEntity.ok(new ApiResponse(true, "Coupon status updated!", updated));
        } catch (IllegalArgumentException | SecurityException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }
}
