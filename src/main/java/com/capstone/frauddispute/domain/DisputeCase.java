package com.capstone.frauddispute.domain;

import java.time.Instant;

public record DisputeCase(String id, DisputeRequest request, InvestigationResult aiResult,
                          CaseStatus status, String reviewer, String reviewComment,
                          Instant createdAt, Instant reviewedAt) {

    public DisputeCase reviewed(CaseStatus newStatus, String reviewer, String comment) {
        return new DisputeCase(id, request, aiResult, newStatus, reviewer, comment, createdAt, Instant.now());
    }
}
