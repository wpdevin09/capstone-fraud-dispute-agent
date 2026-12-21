package com.capstone.frauddispute.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionInfo(
        @NotBlank @Size(max = 64) String transactionId,
        Instant timestamp,
        @NotNull @Positive BigDecimal amount,
        @NotBlank @Size(min = 3, max = 3) String currency,
        @NotBlank @Size(max = 128) String merchant,
        @NotNull TxChannel channel,
        @NotNull TxStatus status) {

    public TransactionInfo withTimestamp(Instant ts) {
        return new TransactionInfo(transactionId, ts, amount, currency, merchant, channel, status);
    }
}
