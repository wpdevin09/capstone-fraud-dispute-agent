package com.capstone.frauddispute.application;

import com.capstone.frauddispute.application.CaseViews.*;
import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.persistence.*;
import com.capstone.frauddispute.persistence.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CaseViewAssembler {

    private final CaseStateService states;
    private final TransactionClaimRepository transactions;
    private final EvidenceItemRepository evidence;
    private final ToolTraceRepository traces;
    private final RecommendationRepository recommendations;
    private final PolicyCitationRepository citations;
    private final HumanReviewRepository reviews;
    private final FraudCaseRepository cases;
    private final AuditService audit;
    private final ObjectMapper mapper;

    public CaseViewAssembler(CaseStateService states, TransactionClaimRepository transactions, EvidenceItemRepository evidence, ToolTraceRepository traces,
                             RecommendationRepository recommendations, PolicyCitationRepository citations, HumanReviewRepository reviews, FraudCaseRepository cases,
                             AuditService audit, ObjectMapper mapper) {
        this.states = states;
        this.transactions = transactions;
        this.evidence = evidence;
        this.traces = traces;
        this.recommendations = recommendations;
        this.citations = citations;
        this.reviews = reviews;
        this.cases = cases;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public FraudCaseContext context(String caseId) {
        FraudCaseEntity c = states.load(caseId);
        ClaimInfo claim = new ClaimInfo(c.recognisesMerchant, c.cardPossession, c.claimedIssue, c.contactOutcome, c.claimNote, c.consentToInvestigate);
        List<AttachmentMeta> attachments = c.attachmentsMetadata == null ? List.of() : read(c.attachmentsMetadata, new TypeReference<>() { });
        CaseIntake intake = new CaseIntake(c.channel, c.customerRef, c.accountAgeBand, c.customerPresent, c.statement, transactionInfos(caseId), claim, attachments);
        return new FraudCaseContext(caseId, c.reportedAt, intake);
    }

    private List<TransactionInfo> transactionInfos(String caseId) {
        return transactions.findByCaseIdOrderByTxnTimestamp(caseId).stream()
                .map(t -> new TransactionInfo(t.transactionRef, t.txnTimestamp, t.amount, t.currency, t.merchant, t.txnChannel, t.txnStatus)).toList();
    }

    @Transactional(readOnly = true)
    public List<CaseSummary> summaries() {
        return cases.findAllByOrderByCreatedAtDesc().stream().map(c -> {
            Optional<RecommendationEntity> r = recommendations.findFirstByCaseIdOrderByCreatedAtDesc(c.caseId);
            return new CaseSummary(c.caseId, c.state, c.channel, c.customerRef, c.claimedIssue, r.map(x -> x.classification).orElse(null), r.map(x -> x.route).orElse(null),
                    c.createdAt, c.updatedAt);
        }).toList();
    }

    @Transactional(readOnly = true)
    public CaseView view(String caseId) {
        FraudCaseEntity c = states.load(caseId);
        FraudCaseContext ctx = context(caseId);
        List<RecommendationView> history = recommendations.findByCaseIdOrderByCreatedAtDesc(caseId).stream().map(this::recommendationView).toList();
        RecommendationView latest = history.isEmpty() ? null : history.get(0);
        List<ToolTraceEntity> allTraces = traces.findByCaseIdOrderByCreatedAt(caseId);
        String runId = latest != null ? latest.recommendationId()
                : allTraces.stream().max(Comparator.comparing(t -> t.createdAt)).map(t -> t.runId).orElse(null);
        List<Evidence> ev = evidence.findByCaseIdOrderByObservedAt(caseId).stream().filter(e -> runId != null && runId.equals(e.runId))
                .map(e -> new Evidence(e.type, e.value, e.severity, e.source, e.observedAt, e.traceId)).toList();
        List<ToolTraceRecord> tr = allTraces.stream().filter(t -> runId != null && runId.equals(t.runId))
                .map(t -> new ToolTraceRecord(t.traceId, t.toolName, t.requestHash, t.status, t.durationMs, t.resultSummary, t.createdAt)).toList();
        List<String> contradictions = ev.stream().filter(e -> e.type() == EvidenceType.CONTRADICTION).map(Evidence::value).toList();
        List<ReviewView> rv = reviews.findByCaseIdOrderByReviewedAt(caseId).stream()
                .map(r -> new ReviewView(r.reviewId, r.recommendationId, r.reviewer, r.disposition, r.finalRoute, r.reason, r.reviewedAt)).toList();
        List<AuditView> av = audit.events(caseId).stream()
                .map(a -> new AuditView("EVT-" + a.eventId, a.eventType, a.actorType, a.eventTimestamp, a.detail, a.payloadHash)).toList();
        return new CaseView(caseId, c.state, c.channel, c.customerRef, c.accountAgeBand, c.statement, c.reportedAt, c.updatedAt, ctx.claim(), ctx.transactions(), ev, tr,
                contradictions, latest, history, rv, av);
    }

    private RecommendationView recommendationView(RecommendationEntity r) {
        FraudCaseRecommendation rec = read(r.payload, new TypeReference<>() { });
        Set<String> cited = rec.policyCitations().stream().map(PolicyCitation::chunkId).collect(Collectors.toSet());
        List<ChunkView> chunks = citations.findByRecommendationId(r.recommendationId).stream()
                .map(p -> new ChunkView(p.chunkId, p.source, p.section, p.documentVersion, p.score, cited.contains(p.chunkId), p.excerpt))
                .sorted(Comparator.comparing((ChunkView x) -> x.score() == null ? 0 : x.score()).reversed()).toList();
        List<String> plan = r.plan == null ? List.of() : read(r.plan, new TypeReference<>() { });
        return new RecommendationView(r.recommendationId, r.mode, r.modelName, r.promptVersion, r.configVersion, r.fallback, r.createdAt, rec, plan, chunks,
                new SlaView(r.slaQueue, r.slaTarget));
    }

    private <T> T read(String json, TypeReference<T> type) {
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored JSON could not be read", e);
        }
    }
}
