package com.capstone.frauddispute.persistence;

import com.capstone.frauddispute.domain.*;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "human_review")
public class HumanReviewEntity {
    @Id
    public String reviewId;
    public String caseId;
    public String recommendationId;
    public String reviewer;
    @Enumerated(EnumType.STRING)
    public ReviewDisposition disposition;
    @Enumerated(EnumType.STRING)
    public Route finalRoute;
    public String reason;
    public Instant reviewedAt;
}
