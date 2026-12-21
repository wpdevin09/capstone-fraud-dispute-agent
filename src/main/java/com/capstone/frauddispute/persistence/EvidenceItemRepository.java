package com.capstone.frauddispute.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceItemRepository extends JpaRepository<EvidenceItemEntity, String> {
    List<EvidenceItemEntity> findByCaseIdOrderByObservedAt(String caseId);
}
