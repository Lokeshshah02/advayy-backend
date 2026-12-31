package com.advayy.backend.repository;

import com.advayy.backend.model.PromoCoupon;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PromoCouponRepository extends MongoRepository<PromoCoupon, String> {
    Optional<PromoCoupon> findByCodeIgnoreCase(String code);
    List<PromoCoupon> findByActiveTrueOrderByCreatedAtDesc();
    List<PromoCoupon> findAllByOrderByCreatedAtDesc();
}
