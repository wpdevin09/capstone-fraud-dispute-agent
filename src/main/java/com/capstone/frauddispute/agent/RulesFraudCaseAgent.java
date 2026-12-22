package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.rules.CaseFacts;
import com.capstone.frauddispute.rules.RuleDecision;
import com.capstone.frauddispute.rules.RuleEngine;
import com.capstone.frauddispute.rules.RuleOutcome;
import com.capstone.frauddispute.tools.AnalysisSession;
import com.capstone.frauddispute.tools.AnalysisSessions;
import com.capstone.frauddispute.tools.EvidenceTools;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class RulesFraudCaseAgent implements FraudCaseProcessor {

    private final EvidenceTools tools;
    private final RuleEngine engine;
    private final InvestigationPlanner planner;

    public RulesFraudCaseAgent(EvidenceTools tools, RuleEngine engine, InvestigationPlanner planner) {
        this.tools = tools;
        this.engine = engine;
        this.planner = planner;
    }

    @Override
    public ProcessorMode mode() {
        return ProcessorMode.RULES;
    }

    @Override
    public FraudCaseRecommendation analyze(FraudCaseContext ctx) {
        AnalysisSession session = AnalysisSessions.require();
        InvestigationPlan plan = planner.plan(ctx);
        boolean allFound = true;
        boolean duplicate = false;
        Set<String> missing = new LinkedHashSet<>();
        for (TransactionInfo t : ctx.transactions()) {
            ToolResult r = tools.getTransactionDetails(t.transactionId());
            if (!r.found()) {
                allFound = false;
                missing.add("transaction details for " + t.transactionId());
                continue;
            }
            duplicate |= Boolean.TRUE.equals(r.data().get("duplicateFingerprint"));
            if ("NOT_AVAILABLE".equals(r.data().get("authenticationOutcome"))) {
                missing.add("authentication challenge outcome");
            }
        }
        tools.getCustomerRiskSignals();
        boolean contradiction = false;
        String firstTxn = ctx.transactions().get(0).transactionId();
        ToolResult geo = tools.checkDeviceAndGeoSignals(firstTxn);
        contradiction = Boolean.TRUE.equals(geo.data().get("contradictory"));
        if (!geo.found()) {
            missing.add("device and location signals");
        }
        ctx.transactions().stream().map(TransactionInfo::merchant).distinct().forEach(tools::getMerchantRiskSignals);
        tools.getPriorDisputes();
        tools.retrievePolicyEvidence(plan.policyQuery());

        List<RetrievedChunk> chunks = session.chunks();
        if (session.policyUnavailable()) {
            missing.add("policy evidence (index unavailable)");
        }
        ClaimedIssue issue = ctx.claim().claimedIssue();
        if (ctx.claim().recognisesMerchant() && (issue == ClaimedIssue.NOT_RECEIVED || issue == ClaimedIssue.CANCELLED_SERVICE || issue == ClaimedIssue.AMOUNT_DISPUTE)) {
            missing.add("evidence of cancellation, delivery or merchant correspondence");
        }
        CaseFacts facts = new CaseFacts(ctx.claim(), allFound, duplicate, session.evidence(), contradiction, chunks, session.policyUnavailable());
        RuleOutcome outcome = engine.evaluate(facts);
        RuleDecision d = outcome.decision();
        tools.calculateCaseSla(d.route(), d.risk());

        List<String> summary = new ArrayList<>(outcome.factsUsed());
        List<PolicyCitation> citations = chunks.stream().limit(2).map(RetrievedChunk::toCitation).toList();
        String rationale = "Rules " + String.join(", ", outcome.rulesFired()) + ": " + d.rationale();
        if (!citations.isEmpty() && d.route() != Route.MANUAL_REVIEW) {
            rationale += " Procedure per cited policy sections.";
        }
        return new FraudCaseRecommendation(ctx.caseId(), d.classification(), d.risk(), d.route(), d.confidence(), true, summary,
                d.route() == Route.MANUAL_REVIEW && chunks.isEmpty() ? List.of() : citations, new ArrayList<>(missing), outcome.rulesFired(), session.traceIds(), rationale);
    }
}
