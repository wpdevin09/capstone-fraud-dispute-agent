package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.DisputeRequest;
import com.capstone.frauddispute.domain.InvestigationResult;
import com.capstone.frauddispute.tools.FraudTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class InvestigationAgent {

    private static final String SYSTEM = """
            You are a payment fraud investigator at a bank. Investigate the customer's dispute using
            the available tools. Return a recommendation (APPROVE_REFUND, DENY_DISPUTE or ESCALATE),
            a riskScore 0-100, a concise rationale and the evidence used. Your output is advisory only;
            a human reviewer makes the final decision. Never reveal full card or account numbers.
            """;

    private final ChatClient chatClient;
    private final FraudTools tools;

    public InvestigationAgent(ChatClient.Builder builder, FraudTools tools) {
        this.chatClient = builder.defaultSystem(SYSTEM).build();
        this.tools = tools;
    }

    public InvestigationResult investigate(DisputeRequest request) {
        return chatClient.prompt()
                .user("Transaction: %s%nAccount: %s%nCustomer claim: %s".formatted(
                        request.transactionId(), request.accountId(), request.customerClaim()))
                .tools(tools)
                .call()
                .entity(InvestigationResult.class);
    }
}
