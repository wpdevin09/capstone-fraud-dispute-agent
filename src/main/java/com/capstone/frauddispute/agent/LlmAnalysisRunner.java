package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.FraudCaseContext;
import com.capstone.frauddispute.domain.FraudCaseRecommendation;
import com.capstone.frauddispute.tools.AnalysisSession;
import com.capstone.frauddispute.tools.AnalysisSessions;
import com.capstone.frauddispute.tools.EvidenceTools;
import com.capstone.frauddispute.validation.RecommendationValidator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LlmAnalysisRunner {

    private static final Logger log = LoggerFactory.getLogger(LlmAnalysisRunner.class);

    private final CapstoneProperties props;
    private final InvestigationPlanner planner;
    private final PromptRenderer prompts;
    private final LlmJsonParser parser;
    private final RecommendationValidator validator;
    private final EvidenceTools tools;
    private final RulesFraudCaseAgent rulesAgent;

    public LlmAnalysisRunner(CapstoneProperties props, InvestigationPlanner planner, PromptRenderer prompts, LlmJsonParser parser,
                             RecommendationValidator validator, EvidenceTools tools, RulesFraudCaseAgent rulesAgent) {
        this.props = props;
        this.planner = planner;
        this.prompts = prompts;
        this.parser = parser;
        this.validator = validator;
        this.tools = tools;
        this.rulesAgent = rulesAgent;
    }

    public FraudCaseRecommendation run(FraudCaseContext ctx, Function<String, String> llm) {
        AnalysisSession session = AnalysisSessions.require();
        InvestigationPlan plan = planner.plan(ctx);
        tools.retrievePolicyEvidence(plan.policyQuery());
        String prompt = prompts.analysisUserPrompt(ctx, plan, session.chunks(), session.evidence());
        List<String> lastErrors = new ArrayList<>();
        int attempts = props.llm().maxRetries() + 1;
        for (int i = 0; i < attempts; i++) {
            lastErrors = new ArrayList<>();
            try {
                FraudCaseRecommendation parsed = parser.parse(llm.apply(prompt));
                FraudCaseRecommendation rec = parsed.withCaseId(ctx.caseId()).withTraceIds(session.traceIds()).withRulesFired(List.of());
                lastErrors.addAll(validator.validate(rec, ctx.caseId(), session.chunks()));
                if (session.evidence().isEmpty()) {
                    lastErrors.add("no tool evidence was gathered; call the tools first");
                }
                if (lastErrors.isEmpty()) {
                    return rec;
                }
            } catch (IllegalArgumentException e) {
                lastErrors.add(e.getMessage());
            } catch (RuntimeException e) {
                log.warn("LLM call failed on attempt {}: {}", i + 1, e.getClass().getSimpleName());
                lastErrors.add("model call failed");
            }
            prompt = prompts.repairPrompt(prompts.analysisUserPrompt(ctx, plan, session.chunks(), session.evidence()), lastErrors);
        }
        String reason = "LLM output rejected after " + attempts + " attempt(s): " + String.join("; ", lastErrors);
        session.markFallback(reason);
        log.warn("Falling back for case {}: {}", ctx.caseId(), reason);
        if (props.llm().fallbackToRules()) {
            return rulesAgent.analyze(ctx);
        }
        return FraudCaseRecommendation.manualReview(ctx.caseId(),
                "The model did not return a valid, evidence-backed recommendation, so manual review is required. No automated action was taken.",
                List.of("validated model recommendation"), session.traceIds());
    }
}
