package com.capstone.frauddispute.knowledge;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

public class LocalHashEmbeddingModel implements EmbeddingModel {

    public static final int DIMENSIONS = 256;
    private static final Set<String> STOP = Set.of("the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "is", "are", "was", "be", "by", "with", "as", "at", "it", "this", "that", "from", "if");

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> out = new ArrayList<>();
        int i = 0;
        for (String text : request.getInstructions()) {
            out.add(new Embedding(embed(text), i++));
        }
        return new EmbeddingResponse(out);
    }

    @Override
    public float[] embed(Document document) {
        return embed(document.getText());
    }

    @Override
    public float[] embed(String text) {
        float[] v = new float[DIMENSIONS];
        for (String token : text.toLowerCase().split("[^a-z0-9]+")) {
            if (token.length() < 2 || STOP.contains(token)) {
                continue;
            }
            String stem = token.length() > 4 && token.endsWith("s") ? token.substring(0, token.length() - 1) : token;
            v[Math.floorMod(stem.hashCode() * 31 + 17, DIMENSIONS)] += 1f;
        }
        double norm = 0;
        for (float f : v) {
            norm += f * f;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < v.length; i++) {
                v[i] /= (float) norm;
            }
        }
        return v;
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }
}
