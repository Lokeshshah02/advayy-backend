package com.advayy.backend.repository;

import com.advayy.backend.model.HelpGuide;
import com.advayy.backend.model.UserRole;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HelpGuideRepository extends MongoRepository<HelpGuide, String> {
    List<HelpGuide> findByTargetRoleAndActiveTrueOrderBySortOrderAscCreatedAtAsc(UserRole targetRole);
    List<HelpGuide> findAllByOrderByTargetRoleAscSortOrderAscCreatedAtAsc();
}
