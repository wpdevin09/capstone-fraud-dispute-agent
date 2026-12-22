package com.capstone.frauddispute;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.capstone.frauddispute.support.AbstractApiTest;
import com.capstone.frauddispute.support.SampleCases;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RulesModeApiTest extends AbstractApiTest {

    private JsonNode rec(String body) throws Exception {
        String id = createCase(body);
        return analyze(id, "rules");
    }

    @Test
    void t01_fraudSampleRoutesToFraudInvestigation() throws Exception {
        JsonNode view = rec(SampleCases.fraud());
        JsonNode r = view.get("recommendation").get("recommendation");
        assertThat(r.get("classification").asText()).isEqualTo("UNAUTHORISED_TRANSACTION");
        assertThat(r.get("recommendedRoute").asText()).isEqualTo("FRAUD_INVESTIGATION");
        assertThat(r.get("riskLevel").asText()).isEqualTo("HIGH");
        assertThat(r.get("humanReviewRequired").asBoolean()).isTrue();
        assertThat(r.get("rulesFired").get(0).asText()).isEqualTo("R-04");
        assertThat(r.get("policyCitations")).isNotEmpty();
        assertThat(r.get("missingInformation").toString()).contains("authentication challenge outcome");
        assertThat(r.get("toolTraceIds")).isNotEmpty();
        assertThat(view.get("state").asText()).isEqualTo("READY_FOR_REVIEW");
        assertThat(view.get("recommendation").get("retrievedChunks")).isNotEmpty();
        assertThat(view.get("recommendation").get("plan")).isNotEmpty();
    }

    @Test
    void t02_recognisedMerchantNonDeliveryGoesToMerchantDispute() throws Exception {
        JsonNode r = rec(SampleCases.merchantDispute()).get("recommendation").get("recommendation");
        assertThat(r.get("recommendedRoute").asText()).isEqualTo("MERCHANT_DISPUTE");
        assertThat(r.get("classification").asText()).isEqualTo("MERCHANT_OR_BILLING_DISPUTE");
        assertThat(r.get("rationale").asText().toLowerCase()).doesNotContain("unauthorised use");
    }

    @Test
    void t03_duplicateFingerprintGoesToPaymentOperations() throws Exception {
        JsonNode r = rec(SampleCases.duplicate()).get("recommendation").get("recommendation");
        assertThat(r.get("recommendedRoute").asText()).isEqualTo("PAYMENT_OPERATIONS");
        assertThat(r.get("rulesFired").get(0).asText()).isEqualTo("R-03");
        assertThat(r.get("evidenceSummary").toString()).contains("TXN-702");
        assertThat(r.get("missingInformation").toString()).doesNotContain("cancellation");
    }

    @Test
    void t04_transactionLookupUnavailableIsInsufficientEvidence() throws Exception {
        JsonNode view = rec(SampleCases.unavailable());
        JsonNode r = view.get("recommendation").get("recommendation");
        assertThat(r.get("classification").asText()).isEqualTo("INSUFFICIENT_EVIDENCE");
        assertThat(r.get("recommendedRoute").asText()).isEqualTo("MANUAL_REVIEW");
        assertThat(r.get("rulesFired").get(0).asText()).isEqualTo("R-01");
        assertThat(view.get("state").asText()).isEqualTo("INCOMPLETE");
        assertThat(view.toString()).doesNotContain("merchantMasked");
    }

    @Test
    void customerQueryGoesToServiceResolution() throws Exception {
        JsonNode r = rec(SampleCases.query()).get("recommendation").get("recommendation");
        assertThat(r.get("recommendedRoute").asText()).isEqualTo("SERVICE_RESOLUTION");
        assertThat(r.get("riskLevel").asText()).isEqualTo("LOW");
    }

    @Test
    void t06_contradictorySignalsAreListedAndConfidenceReduced() throws Exception {
        JsonNode view = rec(SampleCases.contradictory());
        JsonNode r = view.get("recommendation").get("recommendation");
        assertThat(view.get("contradictions")).isNotEmpty();
        assertThat(r.get("rulesFired").toString()).contains("R-07");
        assertThat(r.get("confidence").asDouble()).isLessThan(0.5);
    }

    @Test
    void scenarioSuiteInvokesAtLeastFourDistinctTools() throws Exception {
        Set<String> tools = new HashSet<>();
        for (String body : new String[]{SampleCases.fraud(), SampleCases.merchantDispute(), SampleCases.duplicate(), SampleCases.query()}) {
            rec(body).get("toolTraces").forEach(t -> tools.add(t.get("toolName").asText()));
        }
        assertThat(tools).contains("getTransactionDetails", "getCustomerRiskSignals", "checkDeviceAndGeoSignals", "getMerchantRiskSignals", "getPriorDisputes",
                "retrievePolicyEvidence", "calculateCaseSla");
    }

    @Test
    void t07_rulesResultIsReproducible() throws Exception {
        JsonNode a = rec(SampleCases.fraud()).get("recommendation").get("recommendation");
        JsonNode b = rec(SampleCases.fraud()).get("recommendation").get("recommendation");
        assertThat(a.get("classification")).isEqualTo(b.get("classification"));
        assertThat(a.get("recommendedRoute")).isEqualTo(b.get("recommendedRoute"));
        assertThat(a.get("confidence")).isEqualTo(b.get("confidence"));
        assertThat(a.get("evidenceSummary")).isEqualTo(b.get("evidenceSummary"));
        assertThat(a.get("rulesFired")).isEqualTo(b.get("rulesFired"));
    }

    @Test
    void analyzeIsIdempotentForSameModeAndRecordsStateTransitions() throws Exception {
        String id = createCase(SampleCases.fraud());
        post("/api/cases/" + id + "/analyze?mode=rules", "").andExpect(status().isOk());
        post("/api/cases/" + id + "/analyze?mode=rules", "").andExpect(status().isOk());
        JsonNode view = get(id);
        assertThat(view.get("recommendationHistory")).hasSize(1);
        assertThat(view.get("audit").toString()).contains("NEW -> ENRICHING", "ENRICHING -> READY_FOR_REVIEW");
    }

    @Test
    void t12_reviewerChangesRouteWithoutDeletingOriginal() throws Exception {
        String id = createCase(SampleCases.fraud());
        analyze(id, "rules");
        post("/api/cases/" + id + "/review", "{\"reviewer\":\"alice\",\"disposition\":\"CHANGE_ROUTE\",\"finalRoute\":\"MANUAL_REVIEW\",\"reason\":\"need card network data first\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("RESOLVED"))
                .andExpect(jsonPath("$.reviews[0].finalRoute").value("MANUAL_REVIEW"))
                .andExpect(jsonPath("$.recommendation.recommendation.recommendedRoute").value("FRAUD_INVESTIGATION"));
        JsonNode view = get(id);
        assertThat(view.get("audit").toString()).contains("REVIEW_RECORDED", "UNDER_REVIEW", "RESOLVED");
        post("/api/cases/" + id + "/review", "{\"reviewer\":\"alice\",\"disposition\":\"ACCEPT_RECOMMENDATION\",\"reason\":\"again\"}").andExpect(status().isConflict());
        post("/api/cases/" + id + "/analyze?mode=rules&force=true", "").andExpect(status().isConflict());
        post("/api/cases/" + id + "/reopen", "{\"reviewer\":\"alice\",\"reason\":\"new evidence\"}").andExpect(jsonPath("$.state").value("ENRICHING"));
    }

    @Test
    void auditEventsAreAppendOnlyAndOrdered() throws Exception {
        String id = createCase(SampleCases.query());
        analyze(id, "rules");
        JsonNode first = get(id).get("audit");
        post("/api/cases/" + id + "/start-review", "{\"reviewer\":\"bob\"}").andExpect(status().isOk());
        JsonNode second = get(id).get("audit");
        assertThat(second.size()).isGreaterThan(first.size());
        for (int i = 0; i < first.size(); i++) {
            assertThat(second.get(i)).isEqualTo(first.get(i));
        }
        assertThat(first.get(0).get("eventType").asText()).isEqualTo("CASE_CREATED");
    }

    @Test
    void requestMoreInfoReturnsCaseToEnriching() throws Exception {
        String id = createCase(SampleCases.query());
        analyze(id, "rules");
        post("/api/cases/" + id + "/review", "{\"reviewer\":\"bob\",\"disposition\":\"REQUEST_MORE_INFO\",\"reason\":\"need merchant receipt\"}")
                .andExpect(jsonPath("$.state").value("ENRICHING"));
        post("/api/cases/" + id + "/analyze?mode=rules", "").andExpect(status().isOk()).andExpect(jsonPath("$.state").value("READY_FOR_REVIEW"));
    }

    @Test
    void intakeValidationReturnsStableErrorContract() throws Exception {
        post("/api/cases", SampleCases.fraud().replace("CUST-9F2A", "john@example.com")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED")).andExpect(jsonPath("$.details").isArray());
        post("/api/cases", SampleCases.fraud().replace("\"amount\":249.90", "\"amount\":-5")).andExpect(status().isBadRequest());
        post("/api/cases", SampleCases.fraud().replace("TXN-802", "TXN-801")).andExpect(status().isBadRequest());
        post("/api/cases", SampleCases.fraud().replace("\"USD\"", "\"XXX\"")).andExpect(status().isBadRequest());
        post("/api/cases", SampleCases.fraud().replace("I do not recognise", "Call me on +1 415 555 0123, I do not recognise")).andExpect(status().isBadRequest());
        post("/api/cases", SampleCases.fraud().replace("\"UNAUTHORISED\"", "\"SOMETHING_ELSE\"")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        post("/api/cases", SampleCases.fraud().replace("\"consentToInvestigate\":true", "\"consentToInvestigate\":false")).andExpect(status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/cases/CASE-0000-0000")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void caseIdIsGeneratedServerSideAndMaskedDataOnly() throws Exception {
        String res = post("/api/cases", SampleCases.fraud().replace("{\"channel\"", "{\"caseId\":\"HACK-1\",\"channel\"")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("NEW")).andReturn().getResponse().getContentAsString();
        assertThat(mapper.readTree(res).get("caseId").asText()).matches("CASE-\\d{4}-\\d{4}");
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void knowledgeSearchReturnsSourceMetadataAndScores() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/knowledge/search").param("q", "unrecognised card not present transaction new device"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].chunkId").exists()).andExpect(jsonPath("$[0].source").exists())
                .andExpect(jsonPath("$[0].score").isNumber());
        post("/api/knowledge/ingest", "").andExpect(status().isOk()).andExpect(jsonPath("$.chunks").isNumber());
    }
}
