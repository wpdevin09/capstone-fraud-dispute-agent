package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.ClaimedIssue;
import com.capstone.frauddispute.domain.FraudCaseContext;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class InvestigationPlanner {

    public InvestigationPlan plan(FraudCaseContext ctx) {
        ClaimedIssue issue = ctx.claim().claimedIssue();
        String intent = switch (issue) {
            case UNAUTHORISED -> "Possible unauthorised card-not-present use";
            case NOT_RECEIVED, CANCELLED_SERVICE, AMOUNT_DISPUTE -> "Possible merchant or billing dispute";
            case DUPLICATE -> "Possible duplicate or processing error";
            case QUERY -> "Customer query without loss claim";
        };
        String query = switch (issue) {
            case UNAUTHORISED -> "unrecognised card-not-present transaction fraud investigation device location signals";
            case NOT_RECEIVED, CANCELLED_SERVICE, AMOUNT_DISPUTE -> "merchant billing dispute recognised merchant goods services cancellation amount";
            case DUPLICATE -> "duplicate transaction fingerprint same merchant amount payment operations";
            case QUERY -> "customer query explanation transaction details service resolution";
        };
        return new InvestigationPlan(intent, query, List.of(
                "Classify initial intent: " + intent,
                "Look up each disputed transaction (status, channel, authentication, duplicate fingerprint)",
                "Collect customer risk, device/geo, merchant risk and prior-dispute signals",
                "Retrieve applicable policy chunks (query: " + query + ")",
                "Combine facts, evidence and policy; list contradictions and missing information",
                "Recommend classification, route and risk; calculate SLA; require human review"));
    }
}
