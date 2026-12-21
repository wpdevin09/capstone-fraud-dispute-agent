package com.capstone.frauddispute.domain;

import java.time.Instant;

public record ToolTraceRecord(String traceId, String toolName, String requestHash, String status, long durationMs, String resultSummary, Instant createdAt) {
}
