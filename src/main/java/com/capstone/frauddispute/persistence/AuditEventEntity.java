package com.capstone.frauddispute.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "audit_event")
public class AuditEventEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long eventId;
    public String caseId;
    public String eventType;
    public String actorType;
    @Column(name = "event_timestamp")
    public Instant eventTimestamp;
    public String payloadHash;
    public String detail;
}
