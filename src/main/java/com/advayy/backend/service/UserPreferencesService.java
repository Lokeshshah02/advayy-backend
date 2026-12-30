package com.advayy.backend.service;

import com.advayy.backend.dto.response.UserPreferencesResponse;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.User;
import com.advayy.backend.repository.ProductRepository;
import com.advayy.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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

    public List<Address> getSavedAddresses(String userId) {
        User user = getUser(userId);
        return user.getSavedAddresses() == null ? List.of() : user.getSavedAddresses();
    }

    public List<Address> saveAddress(String userId, Address address) {
        if (address == null
                || isBlank(address.getLine1())
                || isBlank(address.getCity())
                || isBlank(address.getState())
                || isBlank(address.getPincode())) {
            throw new IllegalArgumentException(
                    "Complete street address, city, state, and pincode are required.");
        }
        User user = getUser(userId);
        List<Address> addresses = user.getSavedAddresses() == null
                ? new ArrayList<>()
                : new ArrayList<>(user.getSavedAddresses());

        String id = isBlank(address.getId()) ? UUID.randomUUID().toString() : address.getId().trim();
        Address normalized = Address.builder()
                .id(id)
                .label(isBlank(address.getLabel()) ? "Home" : address.getLabel().trim())
                .line1(address.getLine1().trim())
                .line2(isBlank(address.getLine2()) ? null : address.getLine2().trim())
                .city(address.getCity().trim())
                .state(address.getState().trim())
                .country(isBlank(address.getCountry()) ? "India" : address.getCountry().trim())
                .pincode(address.getPincode().trim())
                .deliveryNote(isBlank(address.getDeliveryNote()) ? null : address.getDeliveryNote().trim())
                .build();

        int existingIndex = -1;
        for (int i = 0; i < addresses.size(); i++) {
            if (id.equals(addresses.get(i).getId())) {
                existingIndex = i;
                break;
            }
        }
        if (existingIndex >= 0) {
            addresses.set(existingIndex, normalized);
        } else {
            addresses.add(normalized);
        }
        user.setSavedAddresses(addresses);
        userRepository.save(user);
        return addresses;
    }

    public List<Address> deleteSavedAddress(String userId, String addressId) {
        User user = getUser(userId);
        List<Address> addresses = user.getSavedAddresses() == null
                ? new ArrayList<>()
                : new ArrayList<>(user.getSavedAddresses());
        if (addresses.removeIf(item -> addressId.equals(item.getId()))) {
            user.setSavedAddresses(addresses);
            userRepository.save(user);
        }
        return addresses;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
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
