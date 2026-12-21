package com.capstone.frauddispute.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

public enum ProcessorMode {
    RULES("rules"), LLM_SPRINGAI("llm-springai"), LLM_LANGCHAIN4J("llm-langchain4j");

    private final String value;

    ProcessorMode(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    public boolean isLlm() {
        return this != RULES;
    }

    @JsonCreator
    public static ProcessorMode fromValue(String text) {
        return Arrays.stream(values())
                .filter(m -> m.value.equalsIgnoreCase(text) || m.name().equalsIgnoreCase(text))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown processor mode: " + text));
    }
}
