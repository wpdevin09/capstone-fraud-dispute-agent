package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.Evidence;
import com.capstone.frauddispute.domain.ToolResult;
import com.capstone.frauddispute.domain.ToolTraceRecord;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ToolExecutor {

    private static final Logger log = LoggerFactory.getLogger(ToolExecutor.class);

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final CapstoneProperties props;
    private final Clock clock;

    public ToolExecutor(CapstoneProperties props, Clock clock) {
        this.props = props;
        this.clock = clock;
    }

    public ToolResult run(AnalysisSession session, String tool, String requestKey, Supplier<ToolResult> body) {
        long start = System.nanoTime();
        ToolResult result;
        try {
            result = CompletableFuture.supplyAsync(body, executor).get(props.tools().timeoutMs(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            result = ToolResult.error(tool, "TIMEOUT", "Tool timed out; no data returned");
        } catch (Exception e) {
            log.warn("Tool {} failed: {}", tool, e.getClass().getSimpleName());
            result = ToolResult.error(tool, "ERROR", "Tool failed safely; no data returned");
        }
        String traceId = "tool-" + UUID.randomUUID().toString().substring(0, 8);
        List<Evidence> tagged = result.evidence().stream().map(e -> e.withTraceId(traceId)).toList();
        result = result.withTrace(traceId, tagged);
        String status = result.found() ? "OK" : result.status();
        long ms = (System.nanoTime() - start) / 1_000_000;
        session.addTrace(new ToolTraceRecord(traceId, tool, AuditService.sha256(tool + "|" + requestKey).substring(0, 16), status, ms,
                truncate(result.summary()), Instant.now(clock)));
        session.addEvidence(tagged);
        return result;
    }

    private static String truncate(String s) {
        return s == null ? null : s.substring(0, Math.min(s.length(), 900));
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
