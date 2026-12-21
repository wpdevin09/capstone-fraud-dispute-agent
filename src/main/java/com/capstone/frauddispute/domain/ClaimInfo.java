package com.capstone.frauddispute.domain;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClaimInfo(
        @NotNull Boolean recognisesMerchant,
        @NotNull Boolean cardPossession,
        @NotNull ClaimedIssue claimedIssue,
        ContactOutcome contactOutcome,
        @Size(max = 500) String note,
        @NotNull Boolean consentToInvestigate) {
}
