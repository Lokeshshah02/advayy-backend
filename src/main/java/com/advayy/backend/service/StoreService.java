package com.advayy.backend.service;

import com.advayy.backend.dto.request.StoreRequest;
import com.advayy.backend.model.Address;
import com.advayy.backend.model.Store;
import com.advayy.backend.repository.StoreRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class StoreService {

    @Autowired
    private StoreRepository storeRepository;

    public List<Store> getNearbyStores(Double latitude, Double longitude, Double radiusInKm) {
        // GeoJSON coordinate order: (longitude, latitude)
        Point point = new Point(longitude, latitude);
        Distance distance = new Distance(radiusInKm, Metrics.KILOMETERS);
        return storeRepository.findByLocationNear(point, distance);
    }

    public Store getStoreById(String id) {
        return storeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Store not found with ID: " + id));
    }

    public Optional<Store> getStoreByManagerId(String managerId) {
        return storeRepository.findByManagerId(managerId);
    }

    public Store createStore(StoreRequest request, String managerId) {
        if (storeRepository.findByManagerId(managerId).isPresent()) {
            throw new IllegalArgumentException("Manager already manages a store! One store allowed per manager.");
        }

        GeoJsonPoint geoPoint = new GeoJsonPoint(request.getLongitude(), request.getLatitude());

        Address address = Address.builder()
                .line1(request.getLine1())
                .line2(request.getLine2())
                .city(request.getCity())
                .state(request.getState())
                .pincode(request.getPincode())
                .build();

        Store store = Store.builder()
                .managerId(managerId)
                .name(request.getName())
                .description(request.getDescription())
                .image(request.getImage())
                .address(address)
                .location(geoPoint)
                .categories(request.getCategories())
                .rating(5.0) // Default rating
                .isOpen(true)
                .openingTime(request.getOpeningTime() != null ? request.getOpeningTime() : "08:00 AM")
                .closingTime(request.getClosingTime() != null ? request.getClosingTime() : "10:00 PM")
                .deliveryRadius(request.getDeliveryRadius())
                .build();

        return storeRepository.save(store);
    }

    public Store updateStore(String id, StoreRequest request, String managerId) {
        Store store = getStoreById(id);
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }

        store.setName(request.getName());
        store.setDescription(request.getDescription());
        if (request.getImage() != null) {
            store.setImage(request.getImage());
        }

        Address address = Address.builder()
                .line1(request.getLine1())
                .line2(request.getLine2())
                .city(request.getCity())
                .state(request.getState())
                .pincode(request.getPincode())
                .build();
        store.setAddress(address);

        GeoJsonPoint geoPoint = new GeoJsonPoint(request.getLongitude(), request.getLatitude());
        store.setLocation(geoPoint);

        if (request.getCategories() != null) {
            store.setCategories(request.getCategories());
        }
        if (request.getOpeningTime() != null) {
            store.setOpeningTime(request.getOpeningTime());
        }
        if (request.getClosingTime() != null) {
            store.setClosingTime(request.getClosingTime());
        }
        store.setDeliveryRadius(request.getDeliveryRadius());

        return storeRepository.save(store);
    }

    public Store toggleStoreStatus(String id, String managerId) {
        Store store = getStoreById(id);
        if (!store.getManagerId().equals(managerId)) {
            throw new SecurityException("Unauthorized: You do not manage this store.");
        }
        store.setIsOpen(!store.getIsOpen());
        return storeRepository.save(store);
    }
}
