package com.advayy.backend.controller;

import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.dto.response.UserPreferencesResponse;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.UserPreferencesService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserPreferencesController {

    @Autowired
    private UserPreferencesService userPreferencesService;

    @Autowired
    private AuthService authService;

    @GetMapping("/preferences")
    public ResponseEntity<?> getPreferences() {
        try {
            User currentUser = authService.getCurrentUser();
            UserPreferencesResponse prefs = userPreferencesService.getPreferences(currentUser.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Preferences loaded successfully!", prefs));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/favorites/stores/{storeId}")
    public ResponseEntity<?> addFavoriteStore(@PathVariable String storeId) {
        try {
            User currentUser = authService.getCurrentUser();
            UserPreferencesResponse prefs = userPreferencesService.addFavoriteStore(currentUser.getId(), storeId);
            return ResponseEntity.ok(new ApiResponse(true, "Store added to favorites!", prefs));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/favorites/stores/{storeId}")
    public ResponseEntity<?> removeFavoriteStore(@PathVariable String storeId) {
        try {
            User currentUser = authService.getCurrentUser();
            UserPreferencesResponse prefs = userPreferencesService.removeFavoriteStore(currentUser.getId(), storeId);
            return ResponseEntity.ok(new ApiResponse(true, "Store removed from favorites!", prefs));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/watchlist/{productId}")
    public ResponseEntity<?> addWatchlistProduct(@PathVariable String productId) {
        try {
            User currentUser = authService.getCurrentUser();
            UserPreferencesResponse prefs = userPreferencesService.addWatchlistProduct(currentUser.getId(), productId);
            return ResponseEntity.ok(new ApiResponse(true, "Added to restock watchlist!", prefs));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/watchlist/{productId}")
    public ResponseEntity<?> removeWatchlistProduct(@PathVariable String productId) {
        try {
            User currentUser = authService.getCurrentUser();
            UserPreferencesResponse prefs = userPreferencesService.removeWatchlistProduct(currentUser.getId(), productId);
            return ResponseEntity.ok(new ApiResponse(true, "Removed from restock watchlist!", prefs));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }
}
