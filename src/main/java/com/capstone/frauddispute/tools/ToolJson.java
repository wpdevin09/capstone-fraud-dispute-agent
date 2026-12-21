package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.domain.ToolResult;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

final class ToolJson {

    private static final JsonMapper MAPPER = JsonMapper.builder().findAndAddModules().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();

    private ToolJson() {
    }

    static String call(java.util.function.Supplier<ToolResult> tool, String name) {
        ToolResult result;
        try {
            result = tool.get();
        } catch (IllegalStateException e) {
            result = ToolResult.error(name, "ERROR", "Tool is not available outside an analysis session");
        }
        try {
            return MAPPER.writeValueAsString(result);
        } catch (Exception e) {
            return "{\"tool\":\"" + name + "\",\"found\":false,\"status\":\"ERROR\",\"summary\":\"serialisation failed\"}";
        }
    }

    static <E extends Enum<E>> E parse(Class<E> type, String value) {
        try {
            return value == null ? null : Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
