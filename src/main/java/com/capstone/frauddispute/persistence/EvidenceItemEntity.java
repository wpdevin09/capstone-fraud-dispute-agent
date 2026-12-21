package com.capstone.frauddispute.persistence;

import com.capstone.frauddispute.domain.*;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "evidence_item")
public class EvidenceItemEntity {
    @Id
    public String evidenceId;
    public String caseId;
    @Enumerated(EnumType.STRING)
    public EvidenceType type;
    @Column(name = "evidence_value")
    public String value;
    @Enumerated(EnumType.STRING)
    public Severity severity;
    public String source;
    public Instant observedAt;
    public String traceId;
    public String runId;
}
