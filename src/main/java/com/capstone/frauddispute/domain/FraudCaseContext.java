package com.capstone.frauddispute.domain;

import java.time.Instant;
import java.util.List;

public record FraudCaseContext(String caseId, Instant reportedAt, CaseIntake intake) {

    public String customerRef() {
        return intake.customerRef();
    }

    public List<TransactionInfo> transactions() {
        return intake.transactions();
    }

    public ClaimInfo claim() {
        return intake.claim();
    }

    public TransactionInfo transaction(String transactionId) {
        return transactions().stream().filter(t -> t.transactionId().equals(transactionId)).findFirst().orElse(null);
    }
}
