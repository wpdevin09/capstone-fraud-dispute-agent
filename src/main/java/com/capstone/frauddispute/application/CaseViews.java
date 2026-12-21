package com.capstone.frauddispute.application;

import com.capstone.frauddispute.domain.*;
import java.time.Instant;
import java.util.List;

public final class CaseViews {
    private CaseViews() {
    }

    public record ChunkView(String chunkId, String source, String section, String documentVersion, Double score, boolean cited, String excerpt) {
    }

    public record SlaView(String queue, Instant targetAt) {
    }

    public record RecommendationView(String recommendationId, ProcessorMode mode, String modelName, String promptVersion, String configVersion, boolean fallback,
                                     Instant createdAt, FraudCaseRecommendation recommendation, List<String> plan, List<ChunkView> retrievedChunks, SlaView sla) {
    }

    public record ReviewView(String reviewId, String recommendationId, String reviewer, ReviewDisposition disposition, Route finalRoute, String reason, Instant reviewedAt) {
    }

    public record AuditView(String eventId, String eventType, String actorType, Instant timestamp, String detail, String payloadHash) {
    }

    public record CaseSummary(String caseId, CaseState state, CaseChannel channel, String customerRef, ClaimedIssue claimedIssue, Classification classification, Route route,
                              Instant createdAt, Instant updatedAt) {
    }

    public record CaseView(String caseId, CaseState state, CaseChannel channel, String customerRef, AccountAgeBand accountAgeBand, String statement, Instant reportedAt,
                           Instant updatedAt, ClaimInfo claim, List<TransactionInfo> transactions, List<Evidence> evidence, List<ToolTraceRecord> toolTraces,
                           List<String> contradictions, RecommendationView recommendation, List<RecommendationView> recommendationHistory, List<ReviewView> reviews,
                           List<AuditView> audit) {
    }

    public record ChatAnswer(String caseId, ProcessorMode mode, String answer) {
    }
}
