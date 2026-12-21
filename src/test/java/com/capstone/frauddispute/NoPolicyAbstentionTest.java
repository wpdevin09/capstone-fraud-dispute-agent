package com.capstone.frauddispute;

import static org.assertj.core.api.Assertions.assertThat;

import com.capstone.frauddispute.support.AbstractApiTest;
import com.capstone.frauddispute.support.SampleCases;
import com.capstone.frauddispute.support.StubModelConfig;
import com.capstone.frauddispute.support.StubModels;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

@Import(StubModelConfig.class)
@TestPropertySource(properties = "capstone.retrieval.similarity-threshold=0.99")
class NoPolicyAbstentionTest extends AbstractApiTest {

    @Autowired
    StubModels.SpringAi springStub;

    @Test
    void t05_noChunkAboveThresholdMeansManualReviewAndNoInventedProcedure() throws Exception {
        JsonNode view = analyze(createCase(SampleCases.fraud()), "rules");
        JsonNode r = view.get("recommendation").get("recommendation");
        assertThat(r.get("recommendedRoute").asText()).isEqualTo("MANUAL_REVIEW");
        assertThat(r.get("rulesFired").get(0).asText()).isEqualTo("R-02");
        assertThat(r.get("rationale").asText()).contains("Policy evidence was not found");
        assertThat(r.get("policyCitations")).isEmpty();
        assertThat(view.get("recommendation").get("retrievedChunks")).isEmpty();
    }

    @Test
    void llmPromptTellsModelToAbstainWhenNoPolicyContext() throws Exception {
        springStub.seenMessages.clear();
        springStub.script = p -> "{}";
        analyze(createCase(SampleCases.fraud()), "llm-springai");
        assertThat(springStub.seenMessages.get(0).toString()).contains("No policy chunk met the similarity threshold");
    }
}
