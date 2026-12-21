package com.capstone.frauddispute.persistence;

import com.capstone.frauddispute.domain.*;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "fraud_case")
public class FraudCaseEntity {
    @Id
    @Column(name = "case_id")
    public String caseId;
    @Enumerated(EnumType.STRING)
    public CaseState state;
    @Enumerated(EnumType.STRING)
    public CaseChannel channel;
    public String customerRef;
    @Enumerated(EnumType.STRING)
    public AccountAgeBand accountAgeBand;
    public Boolean customerPresent;
    public String statement;
    public boolean consentToInvestigate;
    public boolean recognisesMerchant;
    public boolean cardPossession;
    @Enumerated(EnumType.STRING)
    public ClaimedIssue claimedIssue;
    @Enumerated(EnumType.STRING)
    public ContactOutcome contactOutcome;
    public String claimNote;
    @Lob
    public String attachmentsMetadata;
    public Instant reportedAt;
    public Instant createdAt;
    public Instant updatedAt;
}
