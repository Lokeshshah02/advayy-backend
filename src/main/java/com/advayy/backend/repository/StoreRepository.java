package com.advayy.backend.repository;

import com.advayy.backend.model.Store;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StoreRepository extends MongoRepository<Store, String> {
    Optional<Store> findByName(String name);
    Optional<Store> findByManagerId(String managerId);
    List<Store> findAllByManagerId(String managerId);
    List<Store> findByLocationNear(Point point, Distance maxDistance);
    List<Store> findByIsOpenTrue();
}
