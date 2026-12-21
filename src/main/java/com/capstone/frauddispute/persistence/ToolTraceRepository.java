package com.capstone.frauddispute.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ToolTraceRepository extends JpaRepository<ToolTraceEntity, String> {
    List<ToolTraceEntity> findByCaseIdOrderByCreatedAt(String caseId);
}
