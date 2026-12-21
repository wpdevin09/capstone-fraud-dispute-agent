package com.capstone.frauddispute.persistence;

import com.capstone.frauddispute.domain.*;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "recommendation")
public class RecommendationEntity {
    @Id
    public String recommendationId;
    public String caseId;
    @Enumerated(EnumType.STRING)
    public ProcessorMode mode;
    public String modelName;
    public String promptVersion;
    public String configVersion;
    @Enumerated(EnumType.STRING)
    public Classification classification;
    @Enumerated(EnumType.STRING)
    public Route route;
    @Enumerated(EnumType.STRING)
    public RiskLevel riskLevel;
    public double confidence;
    public boolean humanReviewRequired;
    public boolean fallback;
    @Lob
    public String rationale;
    @Lob
    public String payload;
    @Lob
    public String plan;
    public String slaQueue;
    public Instant slaTarget;
    public Instant createdAt;
}
