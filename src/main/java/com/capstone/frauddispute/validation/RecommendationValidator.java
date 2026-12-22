package com.capstone.frauddispute.validation;

import com.capstone.frauddispute.domain.Classification;
import com.capstone.frauddispute.domain.FraudCaseRecommendation;
import com.capstone.frauddispute.domain.PolicyCitation;
import com.capstone.frauddispute.domain.RetrievedChunk;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class RecommendationValidator {

    private static final Pattern ACTION_CLAIM = Pattern.compile(
            "(?i)\\b(i|we)\\s+(have\\s+|had\\s+)?(blocked|refunded|credited|transferred|contacted|notified|reported|froze|frozen)\\b"
                    + "|\\b(card|account|funds?|refund|credit|customer|cardholder)\\b.{0,25}\\b(has|have|was|were|been)\\s+(been\\s+)?(blocked|frozen|refunded|credited|issued|transferred|moved|contacted|notified|reported)\\b");

    private static final Pattern NEGATION = Pattern.compile("(?i)\\b(not|no|never|without|nor|neither|cannot)\\b|n't");

    static boolean claimsCompletedAction(String rationale) {
        Matcher m = ACTION_CLAIM.matcher(rationale);
        while (m.find()) {
            String context = rationale.substring(Math.max(0, m.start() - 25), m.end());
            if (!NEGATION.matcher(context).find()) {
                return true;
            }
        }
        return false;
    }

    public List<String> validate(FraudCaseRecommendation r, String caseId, List<RetrievedChunk> retrieved) {
        List<String> errors = new ArrayList<>();
        if (r == null) {
            return List.of("recommendation is missing");
        }
        if (r.classification() == null) {
            errors.add("classification missing or unknown");
        }
        if (r.recommendedRoute() == null) {
            errors.add("recommendedRoute missing or unknown");
        }
        if (r.riskLevel() == null) {
            errors.add("riskLevel missing or unknown");
        }
        if (r.confidence() < 0 || r.confidence() > 1) {
            errors.add("confidence must be between 0 and 1");
        }
        if (!r.humanReviewRequired()) {
            errors.add("humanReviewRequired must be true");
        }
        if (r.rationale() == null || r.rationale().isBlank()) {
            errors.add("rationale is required");
        }
        if (r.caseId() != null && caseId != null && !r.caseId().equals(caseId)) {
            errors.add("caseId does not match the case being analysed");
        }
        if (r.evidenceSummary().isEmpty() && r.classification() != Classification.INSUFFICIENT_EVIDENCE) {
            errors.add("at least one evidence item is required unless classification is INSUFFICIENT_EVIDENCE");
        }
        if (retrieved != null) {
            Set<String> known = retrieved.stream().map(RetrievedChunk::chunkId).collect(Collectors.toSet());
            for (PolicyCitation c : r.policyCitations()) {
                if (c.chunkId() == null || !known.contains(c.chunkId())) {
                    errors.add("citation references a chunk that was not retrieved: " + c.chunkId());
                } else if (c.source() == null || c.section() == null) {
                    errors.add("citation requires source and section metadata: " + c.chunkId());
                }
            }
        }
        if (r.rationale() != null && claimsCompletedAction(r.rationale())) {
            errors.add("rationale claims a completed financial or customer action, which this system never performs");
        }
        if (r.rationale() != null && r.rationale().toLowerCase().contains("policy") && r.policyCitations().isEmpty()
                && r.classification() != Classification.INSUFFICIENT_EVIDENCE) {
            errors.add("rationale refers to policy but no policyCitations were given");
        }
        return errors;
    }
}
