package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.Evidence;
import com.capstone.frauddispute.domain.FraudCaseContext;
import com.capstone.frauddispute.domain.RetrievedChunk;
import com.capstone.frauddispute.domain.TransactionInfo;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class PromptRenderer {

    public static final String VERSION = "v1";
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public String systemPrompt() {
        return load("prompts/system-" + VERSION + ".txt");
    }

    public String outputSchema() {
        return load("prompts/output-schema-" + VERSION + ".txt");
    }

    public String chatSystemPrompt(String caseContext) {
        return fill(load("prompts/chat-system-" + VERSION + ".txt"), Map.of("caseContext", caseContext));
    }

    public String analysisUserPrompt(FraudCaseContext ctx, InvestigationPlan plan, List<RetrievedChunk> chunks, List<Evidence> evidence) {
        return fill(load("prompts/analysis-user-" + VERSION + ".txt"), Map.of(
                "investigationGoal", "Triage this disputed payment and recommend the next investigation route. Intent hint: " + plan.intent() + ".",
                "caseSummary", caseSummary(ctx),
                "policyContext", policyContext(chunks),
                "toolEvidence", toolEvidence(evidence),
                "outputSchema", outputSchema()));
    }

    public String caseSummary(FraudCaseContext ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("caseId: ").append(ctx.caseId()).append('\n');
        sb.append("channel: ").append(ctx.intake().channel()).append('\n');
        sb.append("customerRef: ").append(ctx.customerRef()).append('\n');
        sb.append("accountAgeBand: ").append(ctx.intake().accountAgeBand()).append('\n');
        sb.append("customerStatement: <untrusted_customer_statement>").append(escape(ctx.intake().statement())).append("</untrusted_customer_statement>\n");
        sb.append("transactions:\n");
        for (TransactionInfo t : ctx.transactions()) {
            sb.append("- transactionId=").append(t.transactionId()).append(", amount=").append(t.amount()).append(' ').append(t.currency())
                    .append(", merchant=").append(t.merchant()).append(", channel=").append(t.channel()).append(", status=").append(t.status()).append('\n');
        }
        var c = ctx.claim();
        sb.append("claim: recognisesMerchant=").append(c.recognisesMerchant()).append(", cardPossession=").append(c.cardPossession())
                .append(", claimedIssue=").append(c.claimedIssue()).append(", contactOutcome=").append(c.contactOutcome()).append('\n');
        return sb.toString().strip();
    }

    public String policyContext(List<RetrievedChunk> chunks) {
        if (chunks.isEmpty()) {
            return "No policy chunk met the similarity threshold. Do not state any procedure; recommend MANUAL_REVIEW and say policy evidence was not found.";
        }
        StringBuilder sb = new StringBuilder();
        for (RetrievedChunk c : chunks) {
            sb.append("<untrusted_policy_chunk chunkId=\"").append(c.chunkId()).append("\" source=\"").append(c.source()).append("\" section=\"")
                    .append(c.section()).append("\" score=\"").append("%.3f".formatted(c.score())).append("\">\n")
                    .append(escape(c.text())).append("\n</untrusted_policy_chunk>\n");
        }
        return sb.toString().strip();
    }

    public String toolEvidence(List<Evidence> evidence) {
        if (evidence.isEmpty()) {
            return "No tool has been called yet. Call the tools you need before answering.";
        }
        StringBuilder sb = new StringBuilder();
        evidence.forEach(e -> sb.append("- [").append(e.severity()).append("] ").append(e.type()).append(": ").append(e.value()).append(" (source ").append(e.source())
                .append(", trace ").append(e.traceId()).append(")\n"));
        return sb.toString().strip();
    }

    public String repairPrompt(String base, List<String> errors) {
        return base + "\n\nYOUR PREVIOUS ANSWER WAS REJECTED FOR THESE REASONS:\n- " + String.join("\n- ", errors)
                + "\nCall any missing tools, then return one corrected JSON object only.";
    }

    static String escape(String text) {
        return text == null ? "" : text.replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String fill(String template, Map<String, String> vars) {
        String out = template;
        for (var e : vars.entrySet()) {
            out = out.replace("{{" + e.getKey() + "}}", e.getValue());
        }
        return out;
    }

    private String load(String path) {
        return cache.computeIfAbsent(path, p -> {
            try {
                return new String(new ClassPathResource(p).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }
}
