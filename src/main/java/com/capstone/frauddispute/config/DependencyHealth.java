package com.capstone.frauddispute.config;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

public final class DependencyHealth {
    private DependencyHealth() {
    }

    static Health probe(String name, String url) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            HttpResponse<Void> r = client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.discarding());
            return Health.up().withDetail("reachable", true).withDetail("httpStatus", r.statusCode()).build();
        } catch (Exception e) {
            return Health.up().withDetail("reachable", false).withDetail("note", name + " is optional for rules mode; LLM mode and RAG need it").build();
        }
    }

    @Component("ollama")
    public static class OllamaHealth implements HealthIndicator {
        private final String url;

        public OllamaHealth(@Value("${spring.ai.ollama.base-url}") String base) {
            this.url = base.replaceAll("/+$", "") + "/api/tags";
        }

        @Override
        public Health health() {
            return probe("Ollama", url);
        }
    }

    @Component("llmGateway")
    public static class GatewayHealth implements HealthIndicator {
        private final String url;

        public GatewayHealth(CapstoneProperties props) {
            this.url = props.llm().baseUrl();
        }

        @Override
        public Health health() {
            return probe("LLM gateway", url);
        }
    }
}
