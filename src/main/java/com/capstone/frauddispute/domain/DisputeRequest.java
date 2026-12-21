package com.capstone.frauddispute.domain;

import jakarta.validation.constraints.NotBlank;

public record DisputeRequest(@NotBlank String transactionId, @NotBlank String accountId,
                             @NotBlank String customerClaim) {}
