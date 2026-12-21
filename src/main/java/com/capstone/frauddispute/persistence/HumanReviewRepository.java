package com.capstone.frauddispute.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HumanReviewRepository extends JpaRepository<HumanReviewEntity, String> {
    List<HumanReviewEntity> findByCaseIdOrderByReviewedAt(String caseId);
}
