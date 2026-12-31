package com.advayy.backend.repository;

import com.advayy.backend.model.DeletedProfile;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeletedProfileRepository extends MongoRepository<DeletedProfile, String> {
    List<DeletedProfile> findAllByOrderByDeletedAtDesc();
}
