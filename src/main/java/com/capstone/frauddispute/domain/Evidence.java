package com.capstone.frauddispute.domain;

import java.time.Instant;

public record Evidence(EvidenceType type, String value, Severity severity, String source, Instant observedAt, String traceId) {

    public Evidence withTraceId(String id) {
        return new Evidence(type, value, severity, source, observedAt, id);
    }
}
