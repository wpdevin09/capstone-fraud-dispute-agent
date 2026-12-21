package com.capstone.frauddispute.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record Transaction(String id, String accountId, String merchant, String country,
                          BigDecimal amount, String currency, Instant timestamp) {}
