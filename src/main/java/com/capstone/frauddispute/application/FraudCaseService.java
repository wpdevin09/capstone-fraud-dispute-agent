package com.capstone.frauddispute.application;

import com.capstone.frauddispute.agent.InvestigationPlan;
import com.capstone.frauddispute.agent.InvestigationPlanner;
import com.capstone.frauddispute.agent.ProcessorRegistry;
import com.capstone.frauddispute.agent.PromptRenderer;
import com.capstone.frauddispute.application.CaseViews.CaseSummary;
import com.capstone.frauddispute.application.CaseViews.CaseView;
import com.capstone.frauddispute.application.Exceptions.AnalysisFailedException;
import com.capstone.frauddispute.application.Exceptions.InvalidStateException;
import com.capstone.frauddispute.audit.AuditEventType;
import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.persistence.*;
import com.capstone.frauddispute.persistence.*;
import com.capstone.frauddispute.tools.AnalysisSession;
import com.capstone.frauddispute.tools.AnalysisSessions;
import com.capstone.frauddispute.tools.EvidenceTools;
import com.capstone.frauddispute.tools.SlaCalculator;
import com.capstone.frauddispute.validation.IntakeValidator;
import com.capstone.frauddispute.validation.RecommendationValidator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class FraudCaseService {

    private static final Logger log = LoggerFactory.getLogger(FraudCaseService.class);

    private final FraudCaseRepository cases;
    private final TransactionClaimRepository transactions;
    private final ToolTraceRepository traces;
    private final EvidenceItemRepository evidence;
    private final RecommendationRepository recommendations;
    private final PolicyCitationRepository citations;
    private final AuditService audit;
    private final IntakeValidator intakeValidator;
    private final RecommendationValidator recommendationValidator;
    private final ProcessorRegistry registry;
    private final InvestigationPlanner planner;
    private final CapstoneProperties props;
    private final CaseStateService states;
    private final CaseViewAssembler assembler;
    private final SlaCalculator slaCalculator;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final EntityManager em;
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

    public FraudCaseService(FraudCaseRepository cases, TransactionClaimRepository transactions, ToolTraceRepository traces, EvidenceItemRepository evidence,
                            RecommendationRepository recommendations, PolicyCitationRepository citations, AuditService audit, IntakeValidator intakeValidator,
                            RecommendationValidator recommendationValidator, ProcessorRegistry registry, InvestigationPlanner planner, CapstoneProperties props,
                            CaseStateService states, CaseViewAssembler assembler, SlaCalculator slaCalculator, TransactionTemplate tx, ObjectMapper mapper, Clock clock,
                            EntityManager em) {
        this.cases = cases;
        this.transactions = transactions;
        this.traces = traces;
        this.evidence = evidence;
        this.recommendations = recommendations;
        this.citations = citations;
        this.audit = audit;
        this.intakeValidator = intakeValidator;
        this.recommendationValidator = recommendationValidator;
        this.registry = registry;
        this.planner = planner;
        this.props = props;
        this.states = states;
        this.assembler = assembler;
        this.slaCalculator = slaCalculator;
        this.tx = tx;
        this.mapper = mapper;
        this.clock = clock;
        this.em = em;
    }

    public CaseView createCase(CaseIntake intake) {
        intakeValidator.validate(intake);
        Instant now = Instant.now(clock);
        String caseId = tx.execute(status -> {
            long seq = ((Number) em.createNativeQuery("SELECT NEXT VALUE FOR case_seq").getSingleResult()).longValue();
            String id = "CASE-%d-%04d".formatted(now.atZone(ZoneOffset.UTC).getYear(), seq);
            FraudCaseEntity c = new FraudCaseEntity();
            c.caseId = id;
            c.state = CaseState.NEW;
            c.channel = intake.channel();
            c.customerRef = intake.customerRef();
            c.accountAgeBand = intake.accountAgeBand();
            c.customerPresent = intake.customerPresent();
            c.statement = intake.statement();
            ClaimInfo claim = intake.claim();
            c.consentToInvestigate = claim.consentToInvestigate();
            c.recognisesMerchant = claim.recognisesMerchant();
            c.cardPossession = claim.cardPossession();
            c.claimedIssue = claim.claimedIssue();
            c.contactOutcome = claim.contactOutcome();
            c.claimNote = claim.note();
            c.attachmentsMetadata = intake.attachmentsMetadata() == null ? null : json(intake.attachmentsMetadata());
            c.reportedAt = now;
            c.createdAt = now;
            c.updatedAt = now;
            cases.save(c);
            for (TransactionInfo t : intake.transactions()) {
                TransactionClaimEntity e = new TransactionClaimEntity();
                e.claimId = "CLM-" + UUID.randomUUID().toString().substring(0, 8);
                e.caseId = id;
                e.transactionRef = t.transactionId();
                e.txnTimestamp = t.timestamp() == null ? now : t.timestamp();
                e.amount = t.amount();
                e.currency = t.currency();
                e.merchant = t.merchant();
                e.txnChannel = t.channel();
                e.txnStatus = t.status();
                e.issueType = claim.claimedIssue();
                transactions.save(e);
            }
            audit.record(id, AuditEventType.CASE_CREATED, ActorType.SERVICE_AGENT, "channel=" + intake.channel() + ", transactions=" + intake.transactions().size());
            return id;
        });
        return assembler.view(caseId);
    }

    public CaseView get(String caseId) {
        return assembler.view(caseId);
    }

    public List<CaseSummary> list() {
        return assembler.summaries();
    }

    public CaseView analyze(String caseId, ProcessorMode requestedMode, boolean force) {
        ProcessorMode mode = requestedMode != null ? requestedMode : props.processorMode();
        if (!inFlight.add(caseId)) {
            throw new InvalidStateException("An analysis is already running for " + caseId);
        }
        try {
            return doAnalyze(caseId, mode, force);
        } finally {
            inFlight.remove(caseId);
        }
    }

    private CaseView doAnalyze(String caseId, ProcessorMode mode, boolean force) {
        FraudCaseEntity c = states.load(caseId);
        Optional<RecommendationEntity> latest = recommendations.findFirstByCaseIdOrderByCreatedAtDesc(caseId);
        boolean analysed = Set.of(CaseState.READY_FOR_REVIEW, CaseState.UNDER_REVIEW, CaseState.RESOLVED).contains(c.state);
        if (!force && analysed && latest.isPresent() && latest.get().mode == mode) {
            return assembler.view(caseId);
        }
        if (c.state == CaseState.RESOLVED || c.state == CaseState.CLOSED || c.state == CaseState.UNDER_REVIEW) {
            throw new InvalidStateException("Case is " + c.state + "; " + (c.state == CaseState.UNDER_REVIEW ? "request more information in the review" : "reopen it (audited) before analysing again"));
        }
        if (c.state != CaseState.ENRICHING) {
            states.transition(caseId, CaseState.ENRICHING, ActorType.INVESTIGATOR, "analysis requested");
        }
        FraudCaseContext ctx = assembler.context(caseId);
        InvestigationPlan plan = planner.plan(ctx);
        audit.record(caseId, AuditEventType.ANALYSIS_STARTED, ActorType.INVESTIGATOR,
                "mode=" + mode.value() + ", model=" + (mode.isLlm() ? modelName(mode) : "n/a (no model)") + ", promptVersion=" + (mode.isLlm() ? PromptRenderer.VERSION : "n/a") + ", configVersion=" + props.configVersion());
        audit.record(caseId, AuditEventType.ANALYSIS_PLAN, ActorType.SYSTEM, "intent=" + plan.intent() + "; steps=" + plan.steps().size() + "; policyQuery=" + plan.policyQuery());

        String runId = "REC-" + UUID.randomUUID().toString().substring(0, 12);
        var scope = AnalysisSessions.open(ctx);
        AnalysisSession session = scope.session();
        FraudCaseRecommendation rec;
        try {
            rec = registry.get(mode).analyze(ctx);
            List<String> errors = recommendationValidator.validate(rec, caseId, session.chunks());
            if (!errors.isEmpty()) {
                session.markFallback("Validation failed: " + String.join("; ", errors));
                rec = FraudCaseRecommendation.manualReview(caseId, "The recommendation failed validation, so manual review is required. No automated action was taken.",
                        List.of("validated recommendation"), session.traceIds());
            }
        } catch (RuntimeException e) {
            log.error("Analysis failed for {}", caseId, e);
            tx.executeWithoutResult(s -> {
                saveTraces(caseId, runId, session);
                audit.record(caseId, AuditEventType.ANALYSIS_FAILED, ActorType.SYSTEM, "processing error: " + e.getClass().getSimpleName());
                states.transition(caseId, CaseState.ERROR, ActorType.SYSTEM, "processing error");
            });
            throw new AnalysisFailedException("Analysis failed; the case is in ERROR state and can be retried");
        } finally {
            scope.close();
        }
        persistResult(caseId, runId, mode, plan, rec, session);
        return assembler.view(caseId);
    }

    private void persistResult(String caseId, String runId, ProcessorMode mode, InvestigationPlan plan, FraudCaseRecommendation rec, AnalysisSession session) {
        tx.executeWithoutResult(status -> {
            Instant now = Instant.now(clock);
            saveTraces(caseId, runId, session);
            for (Evidence e : session.evidence()) {
                EvidenceItemEntity ent = new EvidenceItemEntity();
                ent.evidenceId = "EV-" + UUID.randomUUID().toString().substring(0, 8);
                ent.caseId = caseId;
                ent.type = e.type();
                ent.value = e.value();
                ent.severity = e.severity();
                ent.source = e.source();
                ent.observedAt = e.observedAt();
                ent.traceId = e.traceId();
                ent.runId = runId;
                evidence.save(ent);
            }
            RecommendationEntity r = new RecommendationEntity();
            r.recommendationId = runId;
            r.caseId = caseId;
            r.mode = mode;
            r.modelName = modelName(mode);
            r.promptVersion = mode.isLlm() ? PromptRenderer.VERSION : null;
            r.configVersion = props.configVersion();
            r.classification = rec.classification();
            r.route = rec.recommendedRoute();
            r.riskLevel = rec.riskLevel();
            r.confidence = rec.confidence();
            r.humanReviewRequired = true;
            r.fallback = session.fallbackReason() != null;
            r.rationale = rec.rationale();
            r.payload = json(rec);
            r.plan = json(plan.steps());
            var sla = slaCalculator.calculate(rec.recommendedRoute(), rec.riskLevel(), session.context().reportedAt());
            r.slaQueue = sla.queue();
            r.slaTarget = sla.targetAt();
            r.createdAt = now;
            recommendations.save(r);
            Set<String> cited = rec.policyCitations().stream().map(PolicyCitation::chunkId).collect(Collectors.toSet());
            for (RetrievedChunk k : session.chunks()) {
                PolicyCitationEntity p = new PolicyCitationEntity();
                p.citationId = "CIT-" + UUID.randomUUID().toString().substring(0, 8);
                p.recommendationId = runId;
                p.source = k.source();
                p.section = k.section();
                p.chunkId = k.chunkId();
                p.documentVersion = k.version();
                p.score = k.score();
                p.cited = cited.contains(k.chunkId());
                p.excerpt = k.text().substring(0, Math.min(k.text().length(), 900));
                citations.save(p);
            }
            for (ToolTraceRecord t : session.traces()) {
                audit.record(caseId, AuditEventType.TOOL_CALLED, ActorType.AGENT, "%s %s %dms (%s)".formatted(t.toolName(), t.status(), t.durationMs(), t.traceId()));
            }
            if (!session.chunks().isEmpty()) {
                audit.record(caseId, AuditEventType.POLICY_RETRIEVED, ActorType.SYSTEM,
                        session.chunks().stream().map(k -> k.chunkId() + "=" + "%.3f".formatted(k.score())).collect(Collectors.joining(", ")));
            }
            if (session.fallbackReason() != null) {
                audit.record(caseId, AuditEventType.FALLBACK_USED, ActorType.SYSTEM, session.fallbackReason());
            }
            audit.record(caseId, AuditEventType.RECOMMENDATION_SAVED, ActorType.SYSTEM,
                    "%s %s risk=%s confidence=%.2f humanReviewRequired=true".formatted(rec.classification(), rec.recommendedRoute(), rec.riskLevel(), rec.confidence()));
            boolean lookupFailed = session.traces().stream().anyMatch(t -> t.toolName().equals(EvidenceTools.GET_TRANSACTION) && !t.status().equals("OK"));
            boolean incomplete = rec.classification() == Classification.INSUFFICIENT_EVIDENCE && lookupFailed;
            states.transition(caseId, incomplete ? CaseState.INCOMPLETE : CaseState.READY_FOR_REVIEW, ActorType.SYSTEM,
                    incomplete ? "required evidence unavailable" : "recommendation saved");
        });
    }

    private void saveTraces(String caseId, String runId, AnalysisSession session) {
        for (ToolTraceRecord t : session.traces()) {
            ToolTraceEntity e = new ToolTraceEntity();
            e.traceId = t.traceId();
            e.caseId = caseId;
            e.toolName = t.toolName();
            e.requestHash = t.requestHash();
            e.status = t.status();
            e.durationMs = t.durationMs();
            e.resultSummary = t.resultSummary();
            e.runId = runId;
            e.createdAt = t.createdAt();
            traces.save(e);
        }
    }

    public String modelName(ProcessorMode mode) {
        return mode.isLlm() ? props.llm().modelName() : null;
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
