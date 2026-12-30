package com.advayy.backend.service;

import com.advayy.backend.dto.response.UserPreferencesResponse;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class UserPreferencesService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StoreService storeService;

    @Autowired
    private ProductRepository productRepository;

    public UserPreferencesResponse getPreferences(String userId) {
        User user = getUser(userId);
        return toResponse(user);
    }

    public UserPreferencesResponse addFavoriteStore(String userId, String storeId) {
        storeService.getStoreById(storeId);
        User user = getUser(userId);
        List<String> favorites = mutableCopy(user.getFavoriteStoreIds());
        if (!favorites.contains(storeId)) {
            favorites.add(storeId);
            user.setFavoriteStoreIds(favorites);
            userRepository.save(user);
        }
        return toResponse(user);
    }

    public UserPreferencesResponse removeFavoriteStore(String userId, String storeId) {
        User user = getUser(userId);
        List<String> favorites = mutableCopy(user.getFavoriteStoreIds());
        if (favorites.remove(storeId)) {
            user.setFavoriteStoreIds(favorites);
            userRepository.save(user);
        }
        return toResponse(user);
    }

    public UserPreferencesResponse addWatchlistProduct(String userId, String productId) {
        if (!productRepository.existsById(productId)) {
            throw new IllegalArgumentException("Product not found with ID: " + productId);
        }
        User user = getUser(userId);
        List<String> watchlist = mutableCopy(user.getWatchlistProductIds());
        if (!watchlist.contains(productId)) {
            watchlist.add(productId);
            user.setWatchlistProductIds(watchlist);
            userRepository.save(user);
        }
        return toResponse(user);
    }

    public UserPreferencesResponse removeWatchlistProduct(String userId, String productId) {
        User user = getUser(userId);
        List<String> watchlist = mutableCopy(user.getWatchlistProductIds());
        if (watchlist.remove(productId)) {
            user.setWatchlistProductIds(watchlist);
            userRepository.save(user);
        }
        return toResponse(user);
    }

    private User getUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private List<String> mutableCopy(List<String> source) {
        return source == null ? new ArrayList<>() : new ArrayList<>(source);
    }

    private UserPreferencesResponse toResponse(User user) {
        return new UserPreferencesResponse(
                user.getFavoriteStoreIds() == null ? List.of() : user.getFavoriteStoreIds(),
                user.getWatchlistProductIds() == null ? List.of() : user.getWatchlistProductIds()
        );
    }
}
