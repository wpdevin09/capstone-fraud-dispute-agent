package com.capstone.frauddispute.domain;

import java.util.List;
import java.util.Map;

public record ToolResult(String tool, boolean found, String status, String summary, List<Evidence> evidence, Map<String, Object> data, String traceId) {

    public static ToolResult error(String tool, String status, String summary) {
        return new ToolResult(tool, false, status, summary, List.of(), Map.of(), null);
    }

    public ToolResult withTrace(String id, List<Evidence> tagged) {
        return new ToolResult(tool, found, status, summary, tagged, data, id);
    }
}
