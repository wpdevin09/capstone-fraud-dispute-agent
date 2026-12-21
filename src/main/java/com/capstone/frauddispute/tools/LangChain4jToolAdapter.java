package com.capstone.frauddispute.tools;

import com.capstone.frauddispute.domain.RiskLevel;
import com.capstone.frauddispute.domain.Route;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

@Component
public class LangChain4jToolAdapter {

    private final EvidenceTools tools;

    public LangChain4jToolAdapter(EvidenceTools tools) {
        this.tools = tools;
    }

    @Tool(name = "getTransactionDetails", value = "Retrieve status, channel, authentication outcome, timeline and duplicate fingerprint of one disputed transaction of the current case.")
    public String getTransactionDetails(@P("transactionId from the case summary") String transactionId) {
        return ToolJson.call(() -> tools.getTransactionDetails(transactionId), EvidenceTools.GET_TRANSACTION);
    }

    @Tool(name = "getCustomerRiskSignals", value = "Return account-age band and configured behavioural anomalies for the customer of the current case.")
    public String getCustomerRiskSignals() {
        return ToolJson.call(tools::getCustomerRiskSignals, EvidenceTools.CUSTOMER_RISK);
    }

    @Tool(name = "checkDeviceAndGeoSignals", value = "Compare the device and location of a transaction with recent known patterns.")
    public String checkDeviceAndGeoSignals(@P("transactionId from the case summary") String transactionId) {
        return ToolJson.call(() -> tools.checkDeviceAndGeoSignals(transactionId), EvidenceTools.DEVICE_GEO);
    }

    @Tool(name = "getMerchantRiskSignals", value = "Return training-only merchant category, prior dispute-rate band and risk flags.")
    public String getMerchantRiskSignals(@P("merchant reference from the case summary") String merchant) {
        return ToolJson.call(() -> tools.getMerchantRiskSignals(merchant), EvidenceTools.MERCHANT_RISK);
    }

    @Tool(name = "getPriorDisputes", value = "Summarise the number of recent disputes by lookback band for the customer.")
    public String getPriorDisputes() {
        return ToolJson.call(tools::getPriorDisputes, EvidenceTools.PRIOR_DISPUTES);
    }

    @Tool(name = "calculateCaseSla", value = "Calculate queue and target handling time for a candidate route and risk level.")
    public String calculateCaseSla(@P("FRAUD_INVESTIGATION, MERCHANT_DISPUTE, PAYMENT_OPERATIONS, SERVICE_RESOLUTION or MANUAL_REVIEW") String route,
                                   @P("LOW, MEDIUM or HIGH") String riskLevel) {
        return ToolJson.call(() -> tools.calculateCaseSla(ToolJson.parse(Route.class, route), ToolJson.parse(RiskLevel.class, riskLevel)), EvidenceTools.CASE_SLA);
    }

    @Tool(name = "retrievePolicyEvidence", value = "Search approved policy documents. Returns chunks with source, section, score and text.")
    public String retrievePolicyEvidence(@P("short search query") String query) {
        return ToolJson.call(() -> tools.retrievePolicyEvidence(query), EvidenceTools.POLICY);
    }

    @Tool(name = "saveAuditEvent", value = "Append a short, non-sensitive agent note to the case audit trail.")
    public String saveAuditEvent(@P("short note without personal data") String note) {
        return ToolJson.call(() -> tools.saveAuditEvent(note), EvidenceTools.SAVE_AUDIT);
    }
}
