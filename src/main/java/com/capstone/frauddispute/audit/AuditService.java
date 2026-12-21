package com.capstone.frauddispute.audit;

import com.capstone.frauddispute.domain.ActorType;
import com.capstone.frauddispute.persistence.AuditEventEntity;
import com.capstone.frauddispute.persistence.AuditEventRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditEventRepository repository;
    private final Clock clock;

    public AuditService(AuditEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public AuditEventEntity record(String caseId, AuditEventType type, ActorType actor, String detail) {
        AuditEventEntity e = new AuditEventEntity();
        e.caseId = caseId;
        e.eventType = type.name();
        e.actorType = actor.name();
        e.eventTimestamp = Instant.now(clock);
        e.detail = detail == null ? null : detail.substring(0, Math.min(detail.length(), 500));
        e.payloadHash = sha256(caseId + "|" + type + "|" + actor + "|" + detail);
        return repository.save(e);
    }

    @Transactional(readOnly = true)
    public List<AuditEventEntity> events(String caseId) {
        return repository.findByCaseIdOrderByEventId(caseId);
    }

    public static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
