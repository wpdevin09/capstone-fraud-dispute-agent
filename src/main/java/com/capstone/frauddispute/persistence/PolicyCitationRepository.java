package com.capstone.frauddispute.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyCitationRepository extends JpaRepository<PolicyCitationEntity, String> {
    List<PolicyCitationEntity> findByRecommendationId(String recommendationId);
}
