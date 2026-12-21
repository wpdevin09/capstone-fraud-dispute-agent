package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.FraudCaseRecommendation;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.stereotype.Component;

@Component
public class LlmJsonParser {

    private final ObjectMapper mapper = JsonMapper.builder().findAndAddModules()
            .enable(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    public FraudCaseRecommendation parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("empty model response");
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("response does not contain a JSON object");
        }
        try {
            return mapper.readValue(raw.substring(start, end + 1), FraudCaseRecommendation.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("response is not valid against the schema (check enum values and field types)");
        }
    }
}
