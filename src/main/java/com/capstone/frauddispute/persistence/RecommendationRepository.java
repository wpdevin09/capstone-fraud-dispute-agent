package com.capstone.frauddispute.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationRepository extends JpaRepository<RecommendationEntity, String> {
    List<RecommendationEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);
    Optional<RecommendationEntity> findFirstByCaseIdOrderByCreatedAtDesc(String caseId);
}
