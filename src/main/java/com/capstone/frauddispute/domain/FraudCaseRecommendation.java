package com.capstone.frauddispute.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FraudCaseRecommendation(
        String caseId,
        Classification classification,
        RiskLevel riskLevel,
        Route recommendedRoute,
        double confidence,
        boolean humanReviewRequired,
        List<String> evidenceSummary,
        List<PolicyCitation> policyCitations,
        List<String> missingInformation,
        List<String> rulesFired,
        List<String> toolTraceIds,
        String rationale) {

    public FraudCaseRecommendation {
        evidenceSummary = evidenceSummary == null ? List.of() : List.copyOf(evidenceSummary);
        policyCitations = policyCitations == null ? List.of() : List.copyOf(policyCitations);
        missingInformation = missingInformation == null ? List.of() : List.copyOf(missingInformation);
        rulesFired = rulesFired == null ? List.of() : List.copyOf(rulesFired);
        toolTraceIds = toolTraceIds == null ? List.of() : List.copyOf(toolTraceIds);
    }

    public FraudCaseRecommendation withTraceIds(List<String> ids) {
        return new FraudCaseRecommendation(caseId, classification, riskLevel, recommendedRoute, confidence, humanReviewRequired,
                evidenceSummary, policyCitations, missingInformation, rulesFired, ids, rationale);
    }

    public FraudCaseRecommendation withRulesFired(List<String> ids) {
        return new FraudCaseRecommendation(caseId, classification, riskLevel, recommendedRoute, confidence, humanReviewRequired,
                evidenceSummary, policyCitations, missingInformation, ids, toolTraceIds, rationale);
    }

    public FraudCaseRecommendation withCaseId(String id) {
        return new FraudCaseRecommendation(id, classification, riskLevel, recommendedRoute, confidence, humanReviewRequired,
                evidenceSummary, policyCitations, missingInformation, rulesFired, toolTraceIds, rationale);
    }

    public static FraudCaseRecommendation manualReview(String caseId, String rationale, List<String> missing, List<String> traceIds) {
        return new FraudCaseRecommendation(caseId, Classification.INSUFFICIENT_EVIDENCE, RiskLevel.MEDIUM, Route.MANUAL_REVIEW, 0.2, true,
                List.of("Automated analysis could not produce a validated recommendation"), List.of(), missing, List.of(), traceIds, rationale);
    }
}
