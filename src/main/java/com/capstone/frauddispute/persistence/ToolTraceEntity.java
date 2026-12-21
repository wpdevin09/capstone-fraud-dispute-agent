package com.capstone.frauddispute.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tool_trace")
public class ToolTraceEntity {
    @Id
    public String traceId;
    public String caseId;
    public String toolName;
    public String requestHash;
    public String status;
    public long durationMs;
    public String resultSummary;
    public String runId;
    public Instant createdAt;
}
