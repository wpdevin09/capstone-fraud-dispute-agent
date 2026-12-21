package com.capstone.frauddispute.rules;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.*;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

public final class Rules {

    private Rules() {
    }

    @Component
    public static class R01MissingEvidence implements Rule {
        public String id() { return "R-01"; }

        public Optional<RuleDecision> evaluate(CaseFacts f, CapstoneProperties.Rules c) {
            if (f.transactionEvidenceAvailable()) {
                return Optional.empty();
            }
            return Optional.of(new RuleDecision(id(), Classification.INSUFFICIENT_EVIDENCE, Route.MANUAL_REVIEW, RiskLevel.MEDIUM, 0.2,
                    List.of("Transaction lookup failed or returned no record"),
                    "Required transaction evidence is unavailable, so no classification is made. Manual review and an evidence request are needed."));
        }
    }

    @Component
    public static class R02NoPolicy implements Rule {
        public String id() { return "R-02"; }

        public Optional<RuleDecision> evaluate(CaseFacts f, CapstoneProperties.Rules c) {
            if (!f.chunks().isEmpty()) {
                return Optional.empty();
            }
            String why = f.policyUnavailable() ? "Policy index was unavailable" : "No policy chunk met the similarity threshold";
            return Optional.of(new RuleDecision(id(), Classification.INSUFFICIENT_EVIDENCE, Route.MANUAL_REVIEW, RiskLevel.MEDIUM, 0.3,
                    List.of(why),
                    "Policy evidence was not found, so no procedure is stated. Route to manual review rather than inventing a procedure."));
        }
    }

    @Component
    public static class R03Duplicate implements Rule {
        public String id() { return "R-03"; }

        public Optional<RuleDecision> evaluate(CaseFacts f, CapstoneProperties.Rules c) {
            if (!f.duplicateFound()) {
                return Optional.empty();
            }
            List<String> facts = f.evidence().stream().filter(e -> e.type() == EvidenceType.DUPLICATE).map(Evidence::value).toList();
            return Optional.of(new RuleDecision(id(), Classification.DUPLICATE_OR_PROCESSING_ERROR, Route.PAYMENT_OPERATIONS, RiskLevel.MEDIUM, 0.82, facts,
                    "A duplicate transaction fingerprint was found. Route to payment operations for human review; no reversal was made."));
        }
    }

    @Component
    public static class R04Fraud implements Rule {
        public String id() { return "R-04"; }

        public Optional<RuleDecision> evaluate(CaseFacts f, CapstoneProperties.Rules c) {
            List<Evidence> high = f.evidence().stream().filter(e -> e.severity() == Severity.HIGH).toList();
            Set<String> sources = high.stream().map(Evidence::source).collect(Collectors.toSet());
            if (sources.size() < c.minIndependentHighSignals()) {
                return Optional.empty();
            }
            return Optional.of(new RuleDecision(id(), Classification.UNAUTHORISED_TRANSACTION, Route.FRAUD_INVESTIGATION, RiskLevel.HIGH, 0.86,
                    high.stream().map(e -> e.value() + " [" + e.source() + "]").toList(),
                    "High-severity signals from " + sources.size() + " independent sources support unauthorised use. Route for human fraud review; no automated financial action taken."));
        }
    }

    @Component
    public static class R05Merchant implements Rule {
        public String id() { return "R-05"; }

        public Optional<RuleDecision> evaluate(CaseFacts f, CapstoneProperties.Rules c) {
            ClaimedIssue issue = f.claim().claimedIssue();
            boolean fulfilment = issue == ClaimedIssue.NOT_RECEIVED || issue == ClaimedIssue.CANCELLED_SERVICE || issue == ClaimedIssue.AMOUNT_DISPUTE;
            if (!Boolean.TRUE.equals(f.claim().recognisesMerchant()) || !fulfilment) {
                return Optional.empty();
            }
            return Optional.of(new RuleDecision(id(), Classification.MERCHANT_OR_BILLING_DISPUTE, Route.MERCHANT_DISPUTE, RiskLevel.MEDIUM, 0.8,
                    List.of("Customer recognises the merchant", "Claimed issue: " + issue),
                    "The customer recognises the merchant but disputes fulfilment, cancellation or amount. Route to the merchant dispute queue; fraud is not claimed."));
        }
    }

    @Component
    public static class R06Query implements Rule {
        public String id() { return "R-06"; }

        public Optional<RuleDecision> evaluate(CaseFacts f, CapstoneProperties.Rules c) {
            if (f.claim().claimedIssue() != ClaimedIssue.QUERY) {
                return Optional.empty();
            }
            return Optional.of(new RuleDecision(id(), Classification.CUSTOMER_QUERY, Route.SERVICE_RESOLUTION, RiskLevel.LOW, 0.85,
                    List.of("Customer claims no loss and requests an explanation"),
                    "No loss is claimed; the customer needs an explanation. Route to service resolution."));
        }
    }
}
