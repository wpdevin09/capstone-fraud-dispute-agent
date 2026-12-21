package com.capstone.frauddispute.api;

import com.capstone.frauddispute.domain.ReviewDisposition;
import com.capstone.frauddispute.domain.Route;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ApiDtos {
    private ApiDtos() {
    }

    public record ChatRequest(@NotBlank @Size(max = 1000) String message, String mode) {
    }

    public record ReviewRequest(@NotBlank @Size(max = 64) String reviewer, @NotNull ReviewDisposition disposition, Route finalRoute, @NotBlank @Size(max = 2000) String reason) {
    }

    public record ActorRequest(@NotBlank @Size(max = 64) String reviewer, @Size(max = 2000) String reason) {
    }

    public record StartReviewRequest(@NotBlank @Size(max = 64) String reviewer) {
    }

    public record ErrorResponse(Instant timestamp, int status, String code, String message, List<String> details) {
    }

    public record SearchHit(String chunkId, String documentId, String version, String source, String section, double score, String text) {
    }
}
