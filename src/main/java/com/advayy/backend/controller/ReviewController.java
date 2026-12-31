package com.advayy.backend.controller;

import com.advayy.backend.dto.request.ReviewRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.model.Review;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private AuthService authService;

    @PostMapping("/reviews")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<?> submitReview(@Valid @RequestBody ReviewRequest request) {
        try {
            User currentUser = authService.getCurrentUser();
            Review review = reviewService.submitReview(request, currentUser.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Thank you for your review!", review));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/stores/{storeId}/reviews")
    public ResponseEntity<?> getStoreReviews(@PathVariable String storeId) {
        try {
            List<Review> reviews = reviewService.getStoreReviews(storeId);
            return ResponseEntity.ok(new ApiResponse(true, "Store reviews loaded!", reviews));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }
}
