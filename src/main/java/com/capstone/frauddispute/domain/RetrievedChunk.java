package com.capstone.frauddispute.domain;

public record RetrievedChunk(String chunkId, String documentId, String version, String source, String section, String text, double score) {

    public PolicyCitation toCitation() {
        return new PolicyCitation(source, section, chunkId);
    }
}
