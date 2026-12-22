package com.capstone.frauddispute.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.capstone.frauddispute.agent.LlmJsonParser;
import com.capstone.frauddispute.domain.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.assertThrows;

class RecommendationValidatorTest {

    private final RecommendationValidator validator = new RecommendationValidator();
    private final List<RetrievedChunk> chunks = List.of(new RetrievedChunk("cdp-032", "D", "1.0", "card-dispute-procedure.md", "3.2", "t", 0.8));

    private FraudCaseRecommendation rec(Classification c, boolean review, List<String> evidence, List<PolicyCitation> cites, String rationale, double conf) {
        return new FraudCaseRecommendation("CASE-1", c, RiskLevel.HIGH, Route.FRAUD_INVESTIGATION, conf, review, evidence, cites, List.of(), List.of(), List.of(), rationale);
    }

    private final PolicyCitation good = new PolicyCitation("card-dispute-procedure.md", "3.2", "cdp-032");

    @Test
    void acceptsValidRecommendation() {
        assertThat(validator.validate(rec(Classification.UNAUTHORISED_TRANSACTION, true, List.of("new device"), List.of(good), "Route for review", 0.8), "CASE-1", chunks)).isEmpty();
    }

    @Test
    void rejectsMissingHumanReview() {
        assertThat(validator.validate(rec(Classification.UNAUTHORISED_TRANSACTION, false, List.of("e"), List.of(good), "r", 0.8), "CASE-1", chunks)).anyMatch(e -> e.contains("humanReviewRequired"));
    }

    @Test
    void requiresEvidenceUnlessInsufficientEvidence() {
        assertThat(validator.validate(rec(Classification.UNAUTHORISED_TRANSACTION, true, List.of(), List.of(), "r", 0.8), "CASE-1", chunks)).anyMatch(e -> e.contains("evidence"));
        assertThat(validator.validate(rec(Classification.INSUFFICIENT_EVIDENCE, true, List.of(), List.of(), "r", 0.3), "CASE-1", chunks)).isEmpty();
    }

    @Test
    void rejectsInvalidConfidenceAndWrongCase() {
        assertThat(validator.validate(rec(Classification.CUSTOMER_QUERY, true, List.of("e"), List.of(), "r", 1.5), "CASE-1", chunks)).anyMatch(e -> e.contains("confidence"));
        assertThat(validator.validate(rec(Classification.CUSTOMER_QUERY, true, List.of("e"), List.of(), "r", 0.5), "CASE-2", chunks)).anyMatch(e -> e.contains("caseId"));
    }

    @Test
    void rejectsCitationsThatWereNeverRetrieved() {
        var fake = new PolicyCitation("x.md", "1", "invented-1");
        assertThat(validator.validate(rec(Classification.CUSTOMER_QUERY, true, List.of("e"), List.of(fake), "r", 0.5), "CASE-1", chunks)).anyMatch(e -> e.contains("not retrieved"));
    }

    @Test
    void policyClaimRequiresCitation() {
        assertThat(validator.validate(rec(Classification.CUSTOMER_QUERY, true, List.of("e"), List.of(), "Policy requires escalation", 0.5), "CASE-1", chunks)).anyMatch(e -> e.contains("policy"));
    }

    @Test
    void rejectsClaimsOfCompletedActions() {
        for (String text : List.of("I have blocked the card", "The card has been blocked", "Refund was issued", "The customer was contacted")) {
            assertThat(validator.validate(rec(Classification.CUSTOMER_QUERY, true, List.of("e"), List.of(), text, 0.5), "CASE-1", chunks)).as(text).anyMatch(e -> e.contains("completed"));
        }
        assertThat(validator.validate(rec(Classification.CUSTOMER_QUERY, true, List.of("e"), List.of(), "No automated action taken; reviewer may consider a card block", 0.5), "CASE-1", chunks)).isEmpty();
        for (String ok : List.of("The customer has not been contacted and the card has not been blocked.", "No card block, customer contact or refund has been made.",
                "No refund was issued and nothing has been transferred.", "The card was not blocked; funds were never moved.", "This is a recommendation only. A human decides and no card block, customer contact or other action has been taken.")) {
            assertThat(validator.validate(rec(Classification.CUSTOMER_QUERY, true, List.of("e"), List.of(), ok, 0.5), "CASE-1", chunks)).as(ok).isEmpty();
        }
    }

    @Test
    void parserRejectsUnknownEnumsAndGarbage() {
        LlmJsonParser parser = new LlmJsonParser();
        Executable unknown = () -> parser.parse("{\"classification\":\"MADE_UP\",\"riskLevel\":\"HIGH\"}");
        assertThrows(IllegalArgumentException.class, unknown);
        assertThrows(IllegalArgumentException.class, () -> parser.parse("no json here"));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(""));
        assertThat(parser.parse("```json\n{\"classification\":\"CUSTOMER_QUERY\",\"riskLevel\":\"LOW\",\"recommendedRoute\":\"SERVICE_RESOLUTION\",\"humanReviewRequired\":true}\n```").classification())
                .isEqualTo(Classification.CUSTOMER_QUERY);
    }
}
