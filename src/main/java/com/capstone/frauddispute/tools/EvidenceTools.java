package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.audit.AuditEventType;
import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.knowledge.PolicyKnowledgeService;
import com.capstone.frauddispute.tools.DeterministicSignalGenerator.CustomerProfile;
import com.capstone.frauddispute.validation.PiiGuard;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class EvidenceTools {

    public static final String GET_TRANSACTION = "getTransactionDetails";
    public static final String CUSTOMER_RISK = "getCustomerRiskSignals";
    public static final String DEVICE_GEO = "checkDeviceAndGeoSignals";
    public static final String MERCHANT_RISK = "getMerchantRiskSignals";
    public static final String PRIOR_DISPUTES = "getPriorDisputes";
    public static final String CASE_SLA = "calculateCaseSla";
    public static final String POLICY = "retrievePolicyEvidence";
    public static final String SAVE_AUDIT = "saveAuditEvent";
    private static final List<String> CATEGORIES = List.of("RETAIL", "TRAVEL", "GAMING", "FOOD_DELIVERY", "SOFTWARE");

    private final ToolExecutor executor;
    private final DeterministicSignalGenerator gen;
    private final PolicyKnowledgeService knowledge;
    private final AuditService audit;
    private final CapstoneProperties props;
    private final PiiGuard piiGuard;
    private final SlaCalculator slaCalculator;

    public EvidenceTools(ToolExecutor executor, DeterministicSignalGenerator gen, PolicyKnowledgeService knowledge, AuditService audit,
                         CapstoneProperties props, PiiGuard piiGuard, SlaCalculator slaCalculator) {
        this.executor = executor;
        this.gen = gen;
        this.knowledge = knowledge;
        this.audit = audit;
        this.props = props;
        this.piiGuard = piiGuard;
        this.slaCalculator = slaCalculator;
    }

    public ToolResult getTransactionDetails(String transactionId) {
        AnalysisSession s = AnalysisSessions.require();
        return executor.run(s, GET_TRANSACTION, String.valueOf(transactionId), () -> {
            TransactionInfo t = s.context().transaction(transactionId);
            if (t == null) {
                return ToolResult.error(GET_TRANSACTION, "INVALID_ARGUMENT", "Unknown transactionId for this case: " + transactionId);
            }
            String id = t.transactionId().toUpperCase();
            if (id.startsWith("TXN-ERROR")) {
                throw new IllegalStateException("simulated lookup failure");
            }
            if (id.startsWith("TXN-UNAVAILABLE")) {
                return new ToolResult(GET_TRANSACTION, false, "NOT_FOUND", "Transaction " + transactionId + " could not be retrieved", List.of(),
                        Map.of("found", false), null);
            }
            Instant observed = s.context().reportedAt();
            Instant ts = t.timestamp() == null ? observed : t.timestamp();
            long windowSec = props.tools().duplicateWindowMinutes() * 60;
            List<String> duplicates = s.context().transactions().stream()
                    .filter(o -> !o.transactionId().equals(t.transactionId()) && o.merchant().equals(t.merchant()) && o.amount().compareTo(t.amount()) == 0
                            && Math.abs(Duration.between(ts, o.timestamp() == null ? observed : o.timestamp()).getSeconds()) <= windowSec)
                    .map(TransactionInfo::transactionId).toList();
            String auth = switch (t.channel()) {
                case ECOMMERCE -> "NOT_AVAILABLE";
                case MOBILE_WALLET -> "DEVICE_BIOMETRIC";
                default -> "PIN_VERIFIED";
            };
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("found", true);
            data.put("state", t.status().name());
            data.put("channel", t.channel().name());
            data.put("timestamp", ts.toString());
            data.put("amount", t.amount());
            data.put("currency", t.currency());
            data.put("merchantMasked", maskMerchant(t.merchant()));
            data.put("authenticationOutcome", auth);
            data.put("duplicateFingerprint", !duplicates.isEmpty());
            data.put("duplicateOf", duplicates);
            List<Evidence> ev = new ArrayList<>();
            String src = "transaction-lookup";
            ev.add(new Evidence(EvidenceType.TRANSACTION, "%s %s %s via %s %s at %s".formatted(t.transactionId(), t.status().name().toLowerCase(), t.amount() + " " + t.currency(),
                    t.channel().name().toLowerCase(), "", maskMerchant(t.merchant())).replaceAll("\\s+", " "), Severity.LOW, src, observed, null));
            if (!duplicates.isEmpty()) {
                ev.add(new Evidence(EvidenceType.DUPLICATE, "Same merchant, amount and time window as " + String.join(", ", duplicates), Severity.MEDIUM, src, observed, null));
            }
            return new ToolResult(GET_TRANSACTION, true, "OK", "Transaction " + t.transactionId() + " found (" + t.status() + ", " + t.channel() + ")"
                    + (duplicates.isEmpty() ? "" : ", duplicate fingerprint with " + duplicates), ev, data, null);
        });
    }

    public ToolResult getCustomerRiskSignals() {
        AnalysisSession s = AnalysisSessions.require();
        FraudCaseContext c = s.context();
        return executor.run(s, CUSTOMER_RISK, c.customerRef(), () -> {
            CustomerProfile p = gen.profile(c.customerRef());
            Instant observed = c.reportedAt();
            String src = "customer-risk-profile";
            List<Evidence> ev = new ArrayList<>();
            List<String> signals = new ArrayList<>();
            if (c.intake().accountAgeBand() == AccountAgeBand.UNDER_6_MONTHS) {
                signals.add("Account age under 6 months");
                ev.add(new Evidence(EvidenceType.CUSTOMER_RISK, "Account age under 6 months", Severity.MEDIUM, src, observed, null));
            }
            switch (p) {
                case FRAUD -> {
                    signals.add("Spend velocity 4x above 90-day baseline");
                    ev.add(new Evidence(EvidenceType.CUSTOMER_RISK, "Spend velocity 4x above 90-day baseline", Severity.HIGH, src, observed, null));
                }
                case CONTRADICTORY -> {
                    signals.add("Occasional travel spend in last 12 months");
                    ev.add(new Evidence(EvidenceType.CUSTOMER_RISK, "Occasional travel spend in last 12 months", Severity.LOW, src, observed, null));
                }
                case HASHED -> {
                    if (gen.bucket("cust-risk:" + c.customerRef(), 3) == 0) {
                        signals.add("Spend slightly above typical monthly range");
                        ev.add(new Evidence(EvidenceType.CUSTOMER_RISK, "Spend slightly above typical monthly range", Severity.MEDIUM, src, observed, null));
                    }
                }
                default -> {
                }
            }
            if (ev.isEmpty()) {
                ev.add(new Evidence(EvidenceType.CUSTOMER_RISK, "No configured behavioural anomalies", Severity.LOW, src, observed, null));
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("accountAgeBand", c.intake().accountAgeBand().name());
            data.put("signals", signals);
            data.put("provenance", src);
            return new ToolResult(CUSTOMER_RISK, true, "OK", signals.isEmpty() ? "No customer behavioural anomalies" : String.join("; ", signals), ev, data, null);
        });
    }

    public ToolResult checkDeviceAndGeoSignals(String transactionId) {
        AnalysisSession s = AnalysisSessions.require();
        FraudCaseContext c = s.context();
        return executor.run(s, DEVICE_GEO, c.customerRef() + "|" + transactionId, () -> {
            if (c.transaction(transactionId) == null) {
                return ToolResult.error(DEVICE_GEO, "INVALID_ARGUMENT", "Unknown transactionId for this case: " + transactionId);
            }
            CustomerProfile p = gen.profile(c.customerRef());
            boolean newDevice;
            String geo;
            int distance;
            switch (p) {
                case FRAUD -> { newDevice = true; geo = "STRONG"; distance = 7400; }
                case CONTRADICTORY -> { newDevice = false; geo = "STRONG"; distance = 6100; }
                case BENIGN -> { newDevice = false; geo = "NONE"; distance = 12; }
                default -> {
                    int b = gen.bucket("devgeo:" + c.customerRef() + transactionId, 6);
                    newDevice = b == 0;
                    geo = b == 1 ? "WEAK" : "NONE";
                    distance = b == 1 ? 480 : 20 + b;
                }
            }
            boolean contradictory = !newDevice && geo.equals("STRONG");
            double confidence = contradictory ? 0.45 : p == CustomerProfile.FRAUD ? 0.9 : 0.75;
            Instant observed = c.reportedAt();
            String src = "device-geo-signals";
            List<Evidence> ev = new ArrayList<>();
            ev.add(new Evidence(EvidenceType.DEVICE_GEO, newDevice ? "New device not seen in recent activity" : "Known device",
                    newDevice ? Severity.HIGH : Severity.LOW, src, observed, null));
            ev.add(new Evidence(EvidenceType.DEVICE_GEO, switch (geo) {
                case "STRONG" -> "Geo anomaly: location about " + distance + " km from recent activity";
                case "WEAK" -> "Minor geo deviation of about " + distance + " km";
                default -> "Location consistent with recent activity";
            }, geo.equals("STRONG") ? Severity.HIGH : geo.equals("WEAK") ? Severity.MEDIUM : Severity.LOW, src, observed, null));
            if (contradictory) {
                ev.add(new Evidence(EvidenceType.CONTRADICTION, "Device is recognised but location is inconsistent with recent activity", Severity.MEDIUM, src, observed, null));
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("newDevice", newDevice);
            data.put("geoAnomaly", geo);
            data.put("distanceKm", distance);
            data.put("confidence", confidence);
            data.put("contradictory", contradictory);
            return new ToolResult(DEVICE_GEO, true, "OK", (newDevice ? "New device" : "Known device") + ", geo anomaly " + geo + (contradictory ? ", signals contradictory" : ""), ev, data, null);
        });
    }

    public ToolResult getMerchantRiskSignals(String merchant) {
        AnalysisSession s = AnalysisSessions.require();
        FraudCaseContext c = s.context();
        return executor.run(s, MERCHANT_RISK, String.valueOf(merchant), () -> {
            boolean known = c.transactions().stream().anyMatch(t -> t.merchant().equals(merchant));
            if (!known) {
                return ToolResult.error(MERCHANT_RISK, "INVALID_ARGUMENT", "Unknown merchant for this case: " + merchant);
            }
            String m = merchant.toUpperCase();
            String category = m.startsWith("MRC-STREAM") ? "STREAMING" : CATEGORIES.get(gen.bucket("mcat:" + m, CATEGORIES.size()));
            String band = m.startsWith("MRC-STREAM") ? "HIGH" : gen.bucket("mband:" + m, 2) == 0 ? "LOW" : "MEDIUM";
            List<String> flags = band.equals("HIGH") ? List.of("high prior dispute rate", "recurring subscription descriptor") : List.of();
            Severity sev = Severity.valueOf(band);
            Instant observed = c.reportedAt();
            Evidence e = new Evidence(EvidenceType.MERCHANT_RISK, "Merchant category " + category + ", prior dispute-rate band " + band, sev, "merchant-risk-profile", observed, null);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("category", category);
            data.put("priorDisputeRateBand", band);
            data.put("riskFlags", flags);
            return new ToolResult(MERCHANT_RISK, true, "OK", e.value(), List.of(e), data, null);
        });
    }

    public ToolResult getPriorDisputes() {
        AnalysisSession s = AnalysisSessions.require();
        FraudCaseContext c = s.context();
        return executor.run(s, PRIOR_DISPUTES, c.customerRef(), () -> {
            CustomerProfile p = gen.profile(c.customerRef());
            int d30 = 0;
            int d90 = 0;
            int d365 = 0;
            if (p == CustomerProfile.HASHED || p == CustomerProfile.CONTRADICTORY) {
                d365 = gen.bucket("prior:" + c.customerRef(), 3);
                d90 = Math.min(d365, gen.bucket("prior90:" + c.customerRef(), 2));
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("last30Days", d30);
            data.put("last90Days", d90);
            data.put("last365Days", d365);
            String summary = "Prior disputes: " + d30 + " (30d), " + d90 + " (90d), " + d365 + " (365d)";
            Evidence e = new Evidence(EvidenceType.PRIOR_DISPUTE, summary, d90 >= 2 ? Severity.MEDIUM : Severity.LOW, "dispute-history", c.reportedAt(), null);
            return new ToolResult(PRIOR_DISPUTES, true, "OK", summary, List.of(e), data, null);
        });
    }

    public ToolResult calculateCaseSla(Route route, RiskLevel riskLevel) {
        AnalysisSession s = AnalysisSessions.require();
        FraudCaseContext c = s.context();
        return executor.run(s, CASE_SLA, route + "|" + riskLevel, () -> {
            if (route == null || riskLevel == null) {
                return ToolResult.error(CASE_SLA, "INVALID_ARGUMENT", "route and riskLevel are required");
            }
            SlaCalculator.Sla sla = slaCalculator.calculate(route, riskLevel, c.reportedAt());
            int hours = sla.hours();
            Instant target = sla.targetAt();
            String queue = sla.queue();
            String explanation = sla.explanation();
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("queue", queue);
            data.put("targetAt", target.toString());
            data.put("targetHours", hours);
            data.put("explanation", explanation);
            Evidence e = new Evidence(EvidenceType.SLA, queue + " target " + target + " (" + hours + "h)", Severity.LOW, "sla-calculator", c.reportedAt(), null);
            return new ToolResult(CASE_SLA, true, "OK", queue + " within " + hours + "h", List.of(e), data, null);
        });
    }

    public ToolResult retrievePolicyEvidence(String query) {
        AnalysisSession s = AnalysisSessions.require();
        return executor.run(s, POLICY, String.valueOf(query), () -> {
            if (query == null || query.isBlank()) {
                return ToolResult.error(POLICY, "INVALID_ARGUMENT", "query is required");
            }
            List<RetrievedChunk> chunks;
            try {
                chunks = knowledge.search(query);
            } catch (RuntimeException ex) {
                s.markPolicyUnavailable();
                return ToolResult.error(POLICY, "UNAVAILABLE", "Policy index is unavailable; no policy evidence returned");
            }
            s.addChunks(chunks);
            if (chunks.isEmpty()) {
                return new ToolResult(POLICY, false, "NO_RESULT", "No policy chunk above the similarity threshold", List.of(), Map.of("chunks", List.of()), null);
            }
            List<Map<String, Object>> out = chunks.stream().map(k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("chunkId", k.chunkId());
                m.put("source", k.source());
                m.put("section", k.section());
                m.put("score", Math.round(k.score() * 1000) / 1000.0);
                m.put("text", k.text().substring(0, Math.min(k.text().length(), 600)));
                return m;
            }).toList();
            return new ToolResult(POLICY, true, "OK", chunks.size() + " policy chunk(s) retrieved", List.of(), Map.of("chunks", out), null);
        });
    }

    public ToolResult saveAuditEvent(String note) {
        AnalysisSession s = AnalysisSessions.require();
        return executor.run(s, SAVE_AUDIT, String.valueOf(note), () -> {
            if (note == null || note.isBlank()) {
                return ToolResult.error(SAVE_AUDIT, "INVALID_ARGUMENT", "note is required");
            }
            var e = audit.record(s.context().caseId(), AuditEventType.AGENT_NOTE, ActorType.AGENT, piiGuard.redact(note));
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("eventId", "EVT-" + e.eventId);
            data.put("timestamp", e.eventTimestamp.toString());
            return new ToolResult(SAVE_AUDIT, true, "OK", "Audit event EVT-" + e.eventId + " saved", List.of(), data, null);
        });
    }

    static String maskMerchant(String merchant) {
        int first = merchant.indexOf('-');
        int last = merchant.lastIndexOf('-');
        return first > 0 && last > first ? merchant.substring(0, first) + "-***" + merchant.substring(last) : merchant.charAt(0) + "***";
    }
}
