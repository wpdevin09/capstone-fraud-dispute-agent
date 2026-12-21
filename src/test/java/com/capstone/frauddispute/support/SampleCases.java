package com.capstone.frauddispute.support;

public final class SampleCases {
    private SampleCases() {
    }

    public static String fraud() {
        return """
                {"channel":"CALL_CENTRE","customerRef":"CUST-9F2A","accountAgeBand":"OVER_2_YEARS",
                 "statement":"I do not recognise two online purchases and I still have my card.",
                 "transactions":[
                   {"transactionId":"TXN-801","amount":249.90,"currency":"USD","merchant":"MRC-STREAM-14","channel":"ECOMMERCE","status":"POSTED"},
                   {"transactionId":"TXN-802","amount":89.00,"currency":"USD","merchant":"MRC-STREAM-14","channel":"ECOMMERCE","status":"PENDING"}],
                 "claim":{"recognisesMerchant":false,"cardPossession":true,"claimedIssue":"UNAUTHORISED","consentToInvestigate":true}}
                """;
    }

    public static String merchantDispute() {
        return single("CUST-MERCH-01", "TXN-901", "MRC-SHOP-22", "I paid for an order that never arrived.", true, "NOT_RECEIVED");
    }

    public static String unavailable() {
        return single("CUST-OK-01", "TXN-UNAVAILABLE-1", "MRC-SHOP-23", "I disagree with a charge on my card.", false, "UNAUTHORISED");
    }

    public static String query() {
        return single("CUST-QUERY-01", "TXN-951", "MRC-CAFE-04", "What is this charge on my statement?", true, "QUERY");
    }

    public static String contradictory() {
        return single("CUST-CONTRA-01", "TXN-961", "MRC-SHOP-31", "I do not recognise this purchase.", false, "UNAUTHORISED");
    }

    public static String duplicate() {
        return """
                {"channel":"ONLINE_BANKING","customerRef":"CUST-DUP-01","accountAgeBand":"SIX_TO_24_MONTHS",
                 "statement":"I was charged twice for the same coffee order.",
                 "transactions":[
                   {"transactionId":"TXN-701","timestamp":"2026-12-01T10:00:00Z","amount":24.50,"currency":"USD","merchant":"MRC-CAFE-09","channel":"ECOMMERCE","status":"POSTED"},
                   {"transactionId":"TXN-702","timestamp":"2026-12-01T10:02:00Z","amount":24.50,"currency":"USD","merchant":"MRC-CAFE-09","channel":"ECOMMERCE","status":"POSTED"}],
                 "claim":{"recognisesMerchant":true,"cardPossession":true,"claimedIssue":"DUPLICATE","consentToInvestigate":true}}
                """;
    }

    public static String single(String customerRef, String txn, String merchant, String statement, boolean recognises, String issue) {
        return """
                {"channel":"CALL_CENTRE","customerRef":"%s","accountAgeBand":"OVER_2_YEARS","statement":"%s",
                 "transactions":[{"transactionId":"%s","amount":59.99,"currency":"USD","merchant":"%s","channel":"ECOMMERCE","status":"POSTED"}],
                 "claim":{"recognisesMerchant":%s,"cardPossession":true,"claimedIssue":"%s","consentToInvestigate":true}}
                """.formatted(customerRef, statement, txn, merchant, recognises, issue);
    }
}
