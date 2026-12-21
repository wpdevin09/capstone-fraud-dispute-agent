package com.capstone.frauddispute.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudCaseRepository extends JpaRepository<FraudCaseEntity, String> {
    List<FraudCaseEntity> findAllByOrderByCreatedAtDesc();
}
