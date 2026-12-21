package com.capstone.frauddispute.persistence;

import java.util.List;
import org.springframework.data.repository.Repository;

public interface AuditEventRepository extends Repository<AuditEventEntity, Long> {
    AuditEventEntity save(AuditEventEntity event);
    List<AuditEventEntity> findByCaseIdOrderByEventId(String caseId);
    long count();
}
