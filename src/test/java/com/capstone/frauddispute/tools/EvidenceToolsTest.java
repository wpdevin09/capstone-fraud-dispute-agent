package com.capstone.frauddispute.tools;

import static org.assertj.core.api.Assertions.assertThat;

import com.capstone.frauddispute.domain.*;
import com.capstone.frauddispute.support.AbstractApiTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class EvidenceToolsTest extends AbstractApiTest {

    @Autowired
    EvidenceTools tools;

    private FraudCaseContext ctx(String customerRef, String txn, String merchant) {
        var t = new TransactionInfo(txn, Instant.parse("2026-12-01T10:00:00Z"), new BigDecimal("10.00"), "USD", merchant, TxChannel.ECOMMERCE, TxStatus.POSTED);
        var claim = new ClaimInfo(false, true, ClaimedIssue.UNAUTHORISED, null, null, true);
        return new FraudCaseContext("CASE-T-1", Instant.parse("2026-12-01T12:00:00Z"),
                new CaseIntake(CaseChannel.CALL_CENTRE, customerRef, AccountAgeBand.OVER_2_YEARS, null, "stmt", List.of(t), claim, null));
    }

    @Test
    void t11_sameInputReturnsSameSignals() {
        ToolResult a;
        ToolResult b;
        try (var s = AnalysisSessions.open(ctx("CUST-HASHED1", "TXN-1", "MRC-SHOP-77"))) {
            a = tools.checkDeviceAndGeoSignals("TXN-1");
        }
        try (var s = AnalysisSessions.open(ctx("CUST-HASHED1", "TXN-1", "MRC-SHOP-77"))) {
            b = tools.checkDeviceAndGeoSignals("TXN-1");
        }
        assertThat(a.data()).isEqualTo(b.data());
        assertThat(a.evidence().stream().map(Evidence::value).toList()).isEqualTo(b.evidence().stream().map(Evidence::value).toList());
    }

    @Test
    void traceRecordsEveryCallWithHashAndStatus() {
        try (var scope = AnalysisSessions.open(ctx("CUST-9F2A", "TXN-1", "MRC-STREAM-14"))) {
            ToolResult r = tools.getTransactionDetails("TXN-1");
            tools.getMerchantRiskSignals("MRC-STREAM-14");
            assertThat(scope.session().traces()).hasSize(2);
            assertThat(scope.session().traces().get(0).toolName()).isEqualTo("getTransactionDetails");
            assertThat(scope.session().traces().get(0).requestHash()).hasSize(16);
            assertThat(r.traceId()).isEqualTo(scope.session().traces().get(0).traceId());
            assertThat(r.data().get("authenticationOutcome")).isEqualTo("NOT_AVAILABLE");
            assertThat(r.data().get("merchantMasked")).isEqualTo("MRC-***-14");
        }
    }

    @Test
    void invalidArgumentsAreRejectedSafely() {
        try (var scope = AnalysisSessions.open(ctx("CUST-9F2A", "TXN-1", "MRC-STREAM-14"))) {
            assertThat(tools.getTransactionDetails("TXN-OTHER-CASE").status()).isEqualTo("INVALID_ARGUMENT");
            assertThat(tools.getMerchantRiskSignals("MRC-NOT-IN-CASE").status()).isEqualTo("INVALID_ARGUMENT");
            assertThat(tools.checkDeviceAndGeoSignals("nope").found()).isFalse();
            assertThat(tools.calculateCaseSla(null, null).status()).isEqualTo("INVALID_ARGUMENT");
        }
    }

    @Test
    void unavailableAndFailingLookupsDoNotFabricateData() {
        try (var scope = AnalysisSessions.open(ctx("CUST-OK-1", "TXN-UNAVAILABLE-9", "MRC-SHOP-1"))) {
            ToolResult r = tools.getTransactionDetails("TXN-UNAVAILABLE-9");
            assertThat(r.found()).isFalse();
            assertThat(r.data()).doesNotContainKey("amount");
            assertThat(r.evidence()).isEmpty();
        }
        try (var scope = AnalysisSessions.open(ctx("CUST-OK-1", "TXN-ERROR-9", "MRC-SHOP-1"))) {
            ToolResult r = tools.getTransactionDetails("TXN-ERROR-9");
            assertThat(r.status()).isEqualTo("ERROR");
            assertThat(r.summary()).doesNotContain("simulated");
            assertThat(scope.session().traces().get(0).status()).isEqualTo("ERROR");
        }
    }

    @Test
    void slaDependsOnRouteAndRisk() {
        try (var scope = AnalysisSessions.open(ctx("CUST-9F2A", "TXN-1", "MRC-STREAM-14"))) {
            ToolResult high = tools.calculateCaseSla(Route.FRAUD_INVESTIGATION, RiskLevel.HIGH);
            ToolResult med = tools.calculateCaseSla(Route.MERCHANT_DISPUTE, RiskLevel.MEDIUM);
            assertThat(high.data().get("targetHours")).isEqualTo(12);
            assertThat(med.data().get("targetHours")).isEqualTo(72);
            assertThat(high.data().get("queue")).isEqualTo("FRAUD_INVESTIGATION_QUEUE");
        }
    }

    @Test
    void toolsRequireAnActiveSession() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> tools.getCustomerRiskSignals());
    }
}
