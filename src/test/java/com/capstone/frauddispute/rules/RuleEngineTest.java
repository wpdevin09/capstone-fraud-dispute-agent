package com.capstone.frauddispute.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.support.TestProps;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleEngineTest {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");
    private final CapstoneProperties props = TestProps.defaults();
    private final RuleEngine engine = new RuleEngine(List.of(new Rules.R01MissingEvidence(), new Rules.R02NoPolicy(), new Rules.R03Duplicate(), new Rules.R04Fraud(),
            new Rules.R05Merchant(), new Rules.R06Query()), props);
    private final RetrievedChunk chunk = new RetrievedChunk("cdp-032", "BFS-CARD-DISPUTE-001", "1.0", "card-dispute-procedure.md", "3.2", "text", 0.9);

    private ClaimInfo claim(boolean recognises, ClaimedIssue issue) {
        return new ClaimInfo(recognises, true, issue, null, null, true);
    }

    private Evidence high(String source, String value) {
        return new Evidence(EvidenceType.DEVICE_GEO, value, Severity.HIGH, source, NOW, "t");
    }

    private CaseFacts facts(ClaimInfo claim, boolean txOk, boolean dup, List<Evidence> ev, boolean contradiction, List<RetrievedChunk> chunks) {
        return new CaseFacts(claim, txOk, dup, ev, contradiction, chunks, false);
    }

    @Test
    void r01MissingTransactionEvidenceWinsOverEverything() {
        var o = engine.evaluate(facts(claim(false, ClaimedIssue.UNAUTHORISED), false, true, List.of(high("a", "x"), high("b", "y")), false, List.of(chunk)));
        assertThat(o.rulesFired()).containsExactly("R-01");
        assertThat(o.decision().classification()).isEqualTo(Classification.INSUFFICIENT_EVIDENCE);
        assertThat(o.decision().route()).isEqualTo(Route.MANUAL_REVIEW);
    }

    @Test
    void r02NoPolicyChunkMeansManualReview() {
        var o = engine.evaluate(facts(claim(false, ClaimedIssue.UNAUTHORISED), true, false, List.of(high("a", "x"), high("b", "y")), false, List.of()));
        assertThat(o.rulesFired()).containsExactly("R-02");
        assertThat(o.decision().rationale()).contains("Policy evidence was not found");
    }

    @Test
    void r03DuplicateRoutesToPaymentOperations() {
        var dup = new Evidence(EvidenceType.DUPLICATE, "Same merchant and amount", Severity.MEDIUM, "transaction-lookup", NOW, "t");
        var o = engine.evaluate(facts(claim(true, ClaimedIssue.DUPLICATE), true, true, List.of(dup), false, List.of(chunk)));
        assertThat(o.rulesFired()).containsExactly("R-03");
        assertThat(o.decision().route()).isEqualTo(Route.PAYMENT_OPERATIONS);
        assertThat(o.factsUsed()).contains("Same merchant and amount");
    }

    @Test
    void r04NeedsIndependentSources() {
        var sameSource = engine.evaluate(facts(claim(false, ClaimedIssue.UNAUTHORISED), true, false, List.of(high("device-geo", "new device"), high("device-geo", "geo")), false, List.of(chunk)));
        assertThat(sameSource.rulesFired()).containsExactly("R-99");
        var independent = engine.evaluate(facts(claim(false, ClaimedIssue.UNAUTHORISED), true, false, List.of(high("device-geo", "new device"), high("merchant-risk", "risky")), false, List.of(chunk)));
        assertThat(independent.rulesFired()).containsExactly("R-04");
        assertThat(independent.decision().route()).isEqualTo(Route.FRAUD_INVESTIGATION);
        assertThat(independent.decision().risk()).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void r05RecognisedMerchantWithFulfilmentIssueGoesToMerchantDispute() {
        for (ClaimedIssue issue : List.of(ClaimedIssue.NOT_RECEIVED, ClaimedIssue.CANCELLED_SERVICE, ClaimedIssue.AMOUNT_DISPUTE)) {
            var o = engine.evaluate(facts(claim(true, issue), true, false, List.of(), false, List.of(chunk)));
            assertThat(o.rulesFired()).containsExactly("R-05");
            assertThat(o.decision().route()).isEqualTo(Route.MERCHANT_DISPUTE);
        }
        assertThat(engine.evaluate(facts(claim(false, ClaimedIssue.NOT_RECEIVED), true, false, List.of(), false, List.of(chunk))).rulesFired()).containsExactly("R-99");
    }

    @Test
    void r06QueryGoesToServiceResolution() {
        var o = engine.evaluate(facts(claim(true, ClaimedIssue.QUERY), true, false, List.of(), false, List.of(chunk)));
        assertThat(o.rulesFired()).containsExactly("R-06");
        assertThat(o.decision().risk()).isEqualTo(RiskLevel.LOW);
    }

    @Test
    void r07ContradictionLowersConfidenceOrForcesManualReviewByConfig() {
        var ev = List.of(high("device-geo", "a"), high("merchant-risk", "b"));
        var lowered = engine.evaluate(facts(claim(false, ClaimedIssue.UNAUTHORISED), true, false, ev, true, List.of(chunk)));
        assertThat(lowered.rulesFired()).containsExactly("R-04", "R-07");
        assertThat(lowered.decision().confidence()).isEqualTo(0.86 - 0.25, org.assertj.core.data.Offset.offset(1e-9));
        var strict = new RuleEngine(List.of(new Rules.R04Fraud()), TestProps.with(0.15, new CapstoneProperties.Rules(List.of("R-04"), 2, "MANUAL_REVIEW", 0.25)));
        var forced = strict.evaluate(facts(claim(false, ClaimedIssue.UNAUTHORISED), true, false, ev, true, List.of(chunk)));
        assertThat(forced.decision().route()).isEqualTo(Route.MANUAL_REVIEW);
    }

    @Test
    void priorityComesFromConfiguration() {
        var reversed = new RuleEngine(List.of(new Rules.R03Duplicate(), new Rules.R05Merchant()),
                TestProps.with(0.15, new CapstoneProperties.Rules(List.of("R-05", "R-03"), 2, "LOWER_CONFIDENCE", 0.25)));
        var dup = new Evidence(EvidenceType.DUPLICATE, "dup", Severity.MEDIUM, "t", NOW, "t");
        var o = reversed.evaluate(facts(claim(true, ClaimedIssue.NOT_RECEIVED), true, true, List.of(dup), false, List.of(chunk)));
        assertThat(o.rulesFired()).containsExactly("R-05");
    }

    @Test
    void resultIsReproducible() {
        var f = facts(claim(true, ClaimedIssue.QUERY), true, false, List.of(), false, List.of(chunk));
        assertThat(engine.evaluate(f)).isEqualTo(engine.evaluate(f));
    }
}
