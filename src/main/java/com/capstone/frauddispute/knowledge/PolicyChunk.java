package com.capstone.frauddispute.knowledge;

import java.util.Map;

public record PolicyChunk(String chunkId, String documentId, String version, String source, String section, String title, String text, Map<String, String> header) {
}
