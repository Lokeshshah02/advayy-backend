package com.advayy.backend.repository;

import com.advayy.backend.model.HelpComplaint;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HelpComplaintRepository extends MongoRepository<HelpComplaint, String> {
    List<HelpComplaint> findByUserIdOrderByCreatedAtDesc(String userId);
    List<HelpComplaint> findAllByOrderByCreatedAtDesc();
}
