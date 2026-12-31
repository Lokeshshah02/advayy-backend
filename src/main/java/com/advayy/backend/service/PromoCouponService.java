package com.advayy.backend.service;

import com.advayy.backend.dto.request.PromoCouponRequest;
import com.advayy.backend.model.AdminAuditLog;
import com.advayy.backend.model.PromoCoupon;
import com.advayy.backend.model.Store;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.repository.AdminAuditLogRepository;
import com.advayy.backend.repository.PromoCouponRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class PromoCouponService {

    @Autowired
    private PromoCouponRepository promoCouponRepository;

    @Autowired
    private StoreService storeService;

    @Autowired(required = false)
    private AdminAuditLogRepository adminAuditLogRepository;

    public List<PromoCoupon> getActiveCoupons(String storeId) {
        Instant now = Instant.now();
        return promoCouponRepository.findByActiveTrueOrderByCreatedAtDesc().stream()
                .filter(c -> c.getExpiresAt() == null || c.getExpiresAt().isAfter(now))
                .filter(c -> storeId == null || storeId.isBlank()
                        || c.getStoreId() == null || c.getStoreId().equals(storeId))
                .collect(Collectors.toList());
    }

    public List<PromoCoupon> getAllCoupons() {
        return promoCouponRepository.findAllByOrderByCreatedAtDesc();
    }

    public PromoCoupon createCoupon(PromoCouponRequest request, User actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.STORE_MANAGER) {
            throw new SecurityException("Only admins or store managers can create promo coupons.");
        }
        String normalizedCode = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (promoCouponRepository.findByCodeIgnoreCase(normalizedCode).isPresent()) {
            throw new IllegalArgumentException("Coupon code already exists: " + normalizedCode);
        }

        String storeId = request.getStoreId() != null && !request.getStoreId().isBlank()
                ? request.getStoreId().trim()
                : null;
        String storeName = null;
        if (storeId != null) {
            Store store = storeService.getStoreById(storeId);
            if (actor.getRole() == UserRole.STORE_MANAGER && !Objects.equals(store.getManagerId(), actor.getId())) {
                throw new SecurityException("You can only create coupons for your own store.");
            }
            storeName = store.getName();
        } else if (actor.getRole() != UserRole.ADMIN) {
            throw new SecurityException("Store managers must specify their storeId.");
        }

        String discountType = "PERCENT".equalsIgnoreCase(request.getDiscountType()) ? "PERCENT" : "FLAT";
        if ("PERCENT".equals(discountType) && request.getDiscountValue() > 90.0) {
            throw new IllegalArgumentException("Percentage discount cannot exceed 90%.");
        }

        PromoCoupon coupon = PromoCoupon.builder()
                .code(normalizedCode)
                .storeId(storeId)
                .storeName(storeName)
                .discountType(discountType)
                .discountValue(request.getDiscountValue())
                .minOrderAmount(request.getMinOrderAmount() != null ? Math.max(0.0, request.getMinOrderAmount()) : 0.0)
                .active(request.getActive() == null || request.getActive())
                .createdBy(actor.getId())
                .createdAt(Instant.now())
                .build();

        PromoCoupon saved = promoCouponRepository.save(coupon);
        if (actor.getRole() == UserRole.ADMIN && adminAuditLogRepository != null) {
            adminAuditLogRepository.save(AdminAuditLog.builder()
                    .actorId(actor.getId())
                    .actorEmail(actor.getEmail())
                    .action("CREATE_COUPON")
                    .targetType("COUPON")
                    .targetId(saved.getId())
                    .details("Created coupon " + saved.getCode() + " (" + saved.getDiscountType() + " " + saved.getDiscountValue() + ")")
                    .createdAt(Instant.now())
                    .build());
        }
        return saved;
    }

    public PromoCoupon toggleCoupon(String couponId, User actor) {
        PromoCoupon coupon = promoCouponRepository.findById(couponId)
                .orElseThrow(() -> new IllegalArgumentException("Coupon not found."));
        if (actor.getRole() != UserRole.ADMIN) {
            if (actor.getRole() != UserRole.STORE_MANAGER || coupon.getStoreId() == null) {
                throw new SecurityException("Unauthorized to modify this coupon.");
            }
            Store store = storeService.getStoreById(coupon.getStoreId());
            if (!Objects.equals(store.getManagerId(), actor.getId())) {
                throw new SecurityException("You can only toggle coupons for your own store.");
            }
        }
        coupon.setActive(!Boolean.TRUE.equals(coupon.getActive()));
        PromoCoupon saved = promoCouponRepository.save(coupon);
        if (actor.getRole() == UserRole.ADMIN && adminAuditLogRepository != null) {
            adminAuditLogRepository.save(AdminAuditLog.builder()
                    .actorId(actor.getId())
                    .actorEmail(actor.getEmail())
                    .action("TOGGLE_COUPON")
                    .targetType("COUPON")
                    .targetId(saved.getId())
                    .details("Set coupon " + saved.getCode() + " active=" + saved.getActive())
                    .createdAt(Instant.now())
                    .build());
        }
        return saved;
    }

    public Map<String, Object> validateCoupon(String code, String storeId, Double subtotal) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Enter a coupon code.");
        }
        double safeSubtotal = subtotal != null ? Math.max(0.0, subtotal) : 0.0;
        double discount = calculateDiscount(code, storeId, safeSubtotal);
        return Map.of(
                "code", code.trim().toUpperCase(Locale.ROOT),
                "discountAmount", discount,
                "valid", true
        );
    }

    public double calculateDiscount(String code, String storeId, double subtotal) {
        PromoCoupon coupon = promoCouponRepository.findByCodeIgnoreCase(code.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalArgumentException("Invalid promo coupon code."));
        if (!Boolean.TRUE.equals(coupon.getActive())) {
            throw new IllegalArgumentException("Promo coupon " + coupon.getCode() + " is inactive.");
        }
        if (coupon.getExpiresAt() != null && coupon.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Promo coupon " + coupon.getCode() + " has expired.");
        }
        if (coupon.getStoreId() != null && !Objects.equals(coupon.getStoreId(), storeId)) {
            throw new IllegalArgumentException("Coupon " + coupon.getCode() + " is valid only at " + (coupon.getStoreName() != null ? coupon.getStoreName() : "its issuing store") + ".");
        }
        double minOrder = coupon.getMinOrderAmount() != null ? coupon.getMinOrderAmount() : 0.0;
        if (subtotal < minOrder) {
            throw new IllegalArgumentException("Minimum order of ₹" + Math.round(minOrder) + " required for " + coupon.getCode() + ".");
        }

        double rawDiscount = "PERCENT".equalsIgnoreCase(coupon.getDiscountType())
                ? (subtotal * (coupon.getDiscountValue() != null ? coupon.getDiscountValue() : 0.0)) / 100.0
                : (coupon.getDiscountValue() != null ? coupon.getDiscountValue() : 0.0);

        double capped = Math.min(subtotal, Math.max(0.0, rawDiscount));
        return Math.round(capped * 100.0) / 100.0;
    }
}
