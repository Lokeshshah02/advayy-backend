package com.advayy.backend.repository;

import com.advayy.backend.model.Review;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends MongoRepository<Review, String> {
    Optional<Review> findByOrderId(String orderId);
    List<Review> findByStoreIdOrderByCreatedAtDesc(String storeId);
}
