package com.advayy.backend.repository;

import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends MongoRepository<User, String> {
    Optional<User> findByEmail(String email);
    List<User> findByWatchlistProductIdsContaining(String productId);
    long countByRole(UserRole role);
}
