package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.domain.Transaction;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/** Stubbed data sources. Replace with real core-banking / fraud-engine integrations. */
@Component
public class FraudTools {

    @Tool(description = "Get a transaction by id")
    public Transaction getTransaction(@ToolParam(description = "Transaction id") String transactionId) {
        return new Transaction(transactionId, "ACC-1", "ACME Online", "RO",
                new BigDecimal("899.99"), "USD", Instant.now());
    }

    @Tool(description = "Get recent transactions for an account to detect abnormal patterns")
    public List<Transaction> getRecentTransactions(@ToolParam(description = "Account id") String accountId) {
        return List.of(new Transaction("T-100", accountId, "Local Grocer", "US",
                new BigDecimal("42.10"), "USD", Instant.now().minusSeconds(86400)));
    }

    @Tool(description = "Get a merchant risk score from 0 (safe) to 100 (high risk)")
    public int getMerchantRiskScore(@ToolParam(description = "Merchant name") String merchant) {
        return 72;
    }
}
