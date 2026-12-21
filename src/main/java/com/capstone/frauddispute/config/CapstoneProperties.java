package com.capstone.frauddispute.config;

import com.capstone.frauddispute.domain.ProcessorMode;
import com.capstone.frauddispute.domain.Route;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "capstone")
public record CapstoneProperties(
        @DefaultValue("rules") ProcessorMode processorMode,
        @DefaultValue("true") boolean humanReviewRequired,
        @DefaultValue("v1") String configVersion,
        @DefaultValue Retrieval retrieval,
        @DefaultValue Tools tools,
        @DefaultValue Safety safety,
        @DefaultValue Llm llm,
        @DefaultValue Knowledge knowledge,
        @DefaultValue Memory memory,
        @DefaultValue Rules rules,
        Map<Route, Integer> sla) {

    public record Retrieval(@DefaultValue("4") int topK, @DefaultValue("0.72") double similarityThreshold) {
    }

    public record Tools(@DefaultValue("training-v1") String deterministicSeed, @DefaultValue("2000") long timeoutMs,
                        @DefaultValue("10") long duplicateWindowMinutes) {
    }

    public record Safety(@DefaultValue("false") boolean allowFinancialActions, @DefaultValue("false") boolean allowCustomerContact) {
    }

    public record Llm(@DefaultValue("global.anthropic.claude-sonnet-5-5") String modelName,
                      @DefaultValue("http://localhost:4000") String baseUrl,
                      @DefaultValue("changeme") String apiKey,
                      @DefaultValue("/v1") String langchain4jBasePath,
                      @DefaultValue("0.0") double temperature,
                      @DefaultValue("1") int maxRetries,
                      @DefaultValue("60") int timeoutSeconds,
                      @DefaultValue("false") boolean fallbackToRules) {
    }

    public record Knowledge(@DefaultValue("true") boolean ingestOnStartup, @DefaultValue("ollama") String embeddingProvider,
                            @DefaultValue("classpath:knowledge/*.md") String location) {
    }

    public record Memory(@DefaultValue("20") int maxMessages, @DefaultValue("1440") long ttlMinutes) {
    }

    public record Rules(@DefaultValue({"R-01", "R-02", "R-03", "R-04", "R-05", "R-06"}) List<String> order,
                        @DefaultValue("2") int minIndependentHighSignals,
                        @DefaultValue("LOWER_CONFIDENCE") String contradictionAction,
                        @DefaultValue("0.25") double contradictionConfidencePenalty) {
    }

    public int slaHours(Route route) {
        return sla == null ? 48 : sla.getOrDefault(route, 48);
    }
}
