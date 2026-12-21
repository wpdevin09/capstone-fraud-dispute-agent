package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.domain.RiskLevel;
import com.capstone.frauddispute.domain.Route;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class SpringAiToolAdapter {

    private final EvidenceTools tools;

    public SpringAiToolAdapter(EvidenceTools tools) {
        this.tools = tools;
    }

    @Tool(name = "getTransactionDetails", description = "Retrieve status, channel, authentication outcome, timeline and duplicate fingerprint of one disputed transaction of the current case.")
    public String getTransactionDetails(@ToolParam(description = "transactionId from the case summary") String transactionId) {
        return ToolJson.call(() -> tools.getTransactionDetails(transactionId), EvidenceTools.GET_TRANSACTION);
    }

    @Tool(name = "getCustomerRiskSignals", description = "Return account-age band and configured behavioural anomalies for the customer of the current case.")
    public String getCustomerRiskSignals() {
        return ToolJson.call(tools::getCustomerRiskSignals, EvidenceTools.CUSTOMER_RISK);
    }

    @Tool(name = "checkDeviceAndGeoSignals", description = "Compare the device and location of a transaction with recent known patterns.")
    public String checkDeviceAndGeoSignals(@ToolParam(description = "transactionId from the case summary") String transactionId) {
        return ToolJson.call(() -> tools.checkDeviceAndGeoSignals(transactionId), EvidenceTools.DEVICE_GEO);
    }

    @Tool(name = "getMerchantRiskSignals", description = "Return training-only merchant category, prior dispute-rate band and risk flags.")
    public String getMerchantRiskSignals(@ToolParam(description = "merchant reference from the case summary") String merchant) {
        return ToolJson.call(() -> tools.getMerchantRiskSignals(merchant), EvidenceTools.MERCHANT_RISK);
    }

    @Tool(name = "getPriorDisputes", description = "Summarise the number of recent disputes by lookback band for the customer.")
    public String getPriorDisputes() {
        return ToolJson.call(tools::getPriorDisputes, EvidenceTools.PRIOR_DISPUTES);
    }

    @Tool(name = "calculateCaseSla", description = "Calculate queue and target handling time for a candidate route and risk level.")
    public String calculateCaseSla(@ToolParam(description = "FRAUD_INVESTIGATION, MERCHANT_DISPUTE, PAYMENT_OPERATIONS, SERVICE_RESOLUTION or MANUAL_REVIEW") String route,
                                   @ToolParam(description = "LOW, MEDIUM or HIGH") String riskLevel) {
        return ToolJson.call(() -> tools.calculateCaseSla(ToolJson.parse(Route.class, route), ToolJson.parse(RiskLevel.class, riskLevel)), EvidenceTools.CASE_SLA);
    }

    @Tool(name = "retrievePolicyEvidence", description = "Search approved policy documents. Returns chunks with source, section, score and text.")
    public String retrievePolicyEvidence(@ToolParam(description = "short search query") String query) {
        return ToolJson.call(() -> tools.retrievePolicyEvidence(query), EvidenceTools.POLICY);
    }

    @Tool(name = "saveAuditEvent", description = "Append a short, non-sensitive agent note to the case audit trail.")
    public String saveAuditEvent(@ToolParam(description = "short note without personal data") String note) {
        return ToolJson.call(() -> tools.saveAuditEvent(note), EvidenceTools.SAVE_AUDIT);
    }
}
