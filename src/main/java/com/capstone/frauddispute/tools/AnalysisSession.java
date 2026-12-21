package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.domain.Evidence;
import com.capstone.frauddispute.domain.FraudCaseContext;
import com.capstone.frauddispute.domain.RetrievedChunk;
import com.capstone.frauddispute.domain.ToolTraceRecord;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class AnalysisSession {

    private final FraudCaseContext context;
    private final List<ToolTraceRecord> traces = new CopyOnWriteArrayList<>();
    private final List<Evidence> evidence = new CopyOnWriteArrayList<>();
    private final Map<String, RetrievedChunk> chunks = new LinkedHashMap<>();
    private final AtomicBoolean policyUnavailable = new AtomicBoolean();
    private final AtomicReference<String> fallbackReason = new AtomicReference<>();

    public AnalysisSession(FraudCaseContext context) {
        this.context = context;
    }

    public FraudCaseContext context() {
        return context;
    }

    public void addTrace(ToolTraceRecord trace) {
        traces.add(trace);
    }

    public synchronized void addEvidence(List<Evidence> items) {
        for (Evidence e : items) {
            boolean dup = evidence.stream().anyMatch(x -> x.type() == e.type() && x.value().equals(e.value()) && x.source().equals(e.source()));
            if (!dup) {
                evidence.add(e);
            }
        }
    }

    public synchronized void addChunks(List<RetrievedChunk> found) {
        found.forEach(c -> chunks.merge(c.chunkId(), c, (a, b) -> a.score() >= b.score() ? a : b));
    }

    public void markPolicyUnavailable() {
        policyUnavailable.set(true);
    }

    public void markFallback(String reason) {
        fallbackReason.set(reason);
    }

    public String fallbackReason() {
        return fallbackReason.get();
    }

    public boolean policyUnavailable() {
        return policyUnavailable.get();
    }

    public List<ToolTraceRecord> traces() {
        return List.copyOf(traces);
    }

    public List<Evidence> evidence() {
        return List.copyOf(evidence);
    }

    public synchronized List<RetrievedChunk> chunks() {
        return new ArrayList<>(chunks.values());
    }

    public List<String> traceIds() {
        return traces.stream().map(ToolTraceRecord::traceId).toList();
    }
}
