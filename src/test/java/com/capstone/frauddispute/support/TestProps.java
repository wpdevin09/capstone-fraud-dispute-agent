package com.capstone.frauddispute.support;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.config.CapstoneProperties.*;
import com.capstone.frauddispute.domain.ProcessorMode;
import com.capstone.frauddispute.domain.Route;
import java.util.List;
import java.util.Map;

public final class TestProps {
    private TestProps() {
    }

    public static CapstoneProperties defaults() {
        return with(0.15, new Rules(List.of("R-01", "R-02", "R-03", "R-04", "R-05", "R-06"), 2, "LOWER_CONFIDENCE", 0.25));
    }

    public static CapstoneProperties with(double threshold, Rules rules) {
        return new CapstoneProperties(ProcessorMode.RULES, true, "v1", new Retrieval(4, threshold), new Tools("training-v1", 2000, 10), new Safety(false, false),
                new Llm("test-model", "http://localhost:1", "changeme", "/v1", null, 1, 5, false), new Knowledge(false, "local", "classpath:knowledge/*.md"),
                new Memory(20, 1440), rules,
                Map.of(Route.FRAUD_INVESTIGATION, 24, Route.MERCHANT_DISPUTE, 72, Route.PAYMENT_OPERATIONS, 48, Route.SERVICE_RESOLUTION, 120, Route.MANUAL_REVIEW, 48));
    }
}
