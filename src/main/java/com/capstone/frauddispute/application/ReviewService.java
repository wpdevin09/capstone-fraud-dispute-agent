package com.capstone.frauddispute.application;

import com.capstone.frauddispute.application.CaseViews.CaseView;
import com.capstone.frauddispute.application.Exceptions.InvalidStateException;
import com.capstone.frauddispute.audit.AuditEventType;
import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.persistence.HumanReviewEntity;
import com.capstone.frauddispute.persistence.HumanReviewRepository;
import com.capstone.frauddispute.persistence.RecommendationRepository;
import com.capstone.frauddispute.validation.PiiGuard;
import com.capstone.frauddispute.validation.ValidationException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ReviewService {

    private final CaseStateService states;
    private final HumanReviewRepository reviews;
    private final RecommendationRepository recommendations;
    private final AuditService audit;
    private final CaseViewAssembler assembler;
    private final TransactionTemplate tx;
    private final PiiGuard piiGuard;
    private final Clock clock;

    public ReviewService(CaseStateService states, HumanReviewRepository reviews, RecommendationRepository recommendations, AuditService audit, CaseViewAssembler assembler,
                         TransactionTemplate tx, PiiGuard piiGuard, Clock clock) {
        this.states = states;
        this.reviews = reviews;
        this.recommendations = recommendations;
        this.audit = audit;
        this.assembler = assembler;
        this.tx = tx;
        this.piiGuard = piiGuard;
        this.clock = clock;
    }

    public CaseView startReview(String caseId, String reviewer) {
        tx.executeWithoutResult(s -> {
            CaseState state = states.load(caseId).state;
            if (state == CaseState.UNDER_REVIEW) {
                return;
            }
            states.transition(caseId, CaseState.UNDER_REVIEW, ActorType.REVIEWER, "review started by " + reviewer);
            audit.record(caseId, AuditEventType.REVIEW_STARTED, ActorType.REVIEWER, reviewer);
        });
        return assembler.view(caseId);
    }

    public CaseView record(String caseId, String reviewer, ReviewDisposition disposition, Route finalRoute, String reason) {
        List<String> errors = new java.util.ArrayList<>();
        if (reason == null || reason.isBlank()) {
            errors.add("reason is required");
        } else if (piiGuard.containsPii(reason)) {
            errors.add("reason appears to contain personal data");
        }
        if (disposition == ReviewDisposition.CHANGE_ROUTE && finalRoute == null) {
            errors.add("finalRoute is required when disposition is CHANGE_ROUTE");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Review validation failed", errors);
        }
        tx.executeWithoutResult(s -> {
            CaseState state = states.load(caseId).state;
            if (state != CaseState.READY_FOR_REVIEW && state != CaseState.UNDER_REVIEW) {
                throw new InvalidStateException("Case is " + state + "; a review can only be recorded when it is READY_FOR_REVIEW or UNDER_REVIEW");
            }
            if (state == CaseState.READY_FOR_REVIEW) {
                states.transition(caseId, CaseState.UNDER_REVIEW, ActorType.REVIEWER, "review started by " + reviewer);
            }
            var latest = recommendations.findFirstByCaseIdOrderByCreatedAtDesc(caseId).orElseThrow(() -> new InvalidStateException("No recommendation to review"));
            HumanReviewEntity r = new HumanReviewEntity();
            r.reviewId = "REV-" + UUID.randomUUID().toString().substring(0, 8);
            r.caseId = caseId;
            r.recommendationId = latest.recommendationId;
            r.reviewer = reviewer;
            r.disposition = disposition;
            r.finalRoute = switch (disposition) {
                case ACCEPT_RECOMMENDATION -> latest.route;
                case CHANGE_ROUTE -> finalRoute;
                default -> null;
            };
            r.reason = reason;
            r.reviewedAt = Instant.now(clock);
            reviews.save(r);
            if (disposition == ReviewDisposition.REQUEST_MORE_INFO) {
                audit.record(caseId, AuditEventType.MORE_INFO_REQUESTED, ActorType.REVIEWER, "reviewer=" + reviewer);
                states.transition(caseId, CaseState.ENRICHING, ActorType.REVIEWER, "more information requested");
            } else {
                audit.record(caseId, AuditEventType.REVIEW_RECORDED, ActorType.REVIEWER,
                        "reviewer=%s disposition=%s finalRoute=%s recommended=%s".formatted(reviewer, disposition, r.finalRoute, latest.route));
                states.transition(caseId, CaseState.RESOLVED, ActorType.REVIEWER, disposition.name());
            }
        });
        return assembler.view(caseId);
    }

    public CaseView reopen(String caseId, String reviewer, String reason) {
        requireReason(reason);
        tx.executeWithoutResult(s -> {
            audit.record(caseId, AuditEventType.CASE_REOPENED, ActorType.REVIEWER, "reviewer=" + reviewer + ", reason=" + reason);
            states.transition(caseId, CaseState.ENRICHING, ActorType.REVIEWER, "audited reopen");
        });
        return assembler.view(caseId);
    }

    public CaseView close(String caseId, String reviewer, String reason) {
        requireReason(reason);
        tx.executeWithoutResult(s -> {
            audit.record(caseId, AuditEventType.CASE_CLOSED, ActorType.REVIEWER, "reviewer=" + reviewer + ", reason=" + reason);
            states.transition(caseId, CaseState.CLOSED, ActorType.REVIEWER, "closed while incomplete");
        });
        return assembler.view(caseId);
    }

    private void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("Validation failed", List.of("reason is required"));
        }
    }
}
