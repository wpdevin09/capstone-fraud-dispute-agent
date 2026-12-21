package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.FraudCaseContext;
import com.capstone.frauddispute.domain.FraudCaseRecommendation;
import com.capstone.frauddispute.domain.ProcessorMode;
import com.capstone.frauddispute.memory.CaseMemoryService;
import com.capstone.frauddispute.tools.SpringAiToolAdapter;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Component;

@Component
public class SpringAiFraudCaseAgent implements FraudCaseProcessor, CaseChatResponder {

    private final ChatClient analysisClient;
    private final ChatClient chatClient;
    private final SpringAiToolAdapter toolAdapter;
    private final LlmAnalysisRunner runner;
    private final PromptRenderer prompts;

    public SpringAiFraudCaseAgent(ChatClient.Builder builder, SpringAiToolAdapter toolAdapter, LlmAnalysisRunner runner, PromptRenderer prompts,
                                  CaseMemoryService memory) {
        this.analysisClient = builder.clone().build();
        this.chatClient = builder.clone().defaultAdvisors(MessageChatMemoryAdvisor.builder(memory.springAiMemory()).build()).build();
        this.toolAdapter = toolAdapter;
        this.runner = runner;
        this.prompts = prompts;
    }

    @Override
    public ProcessorMode mode() {
        return ProcessorMode.LLM_SPRINGAI;
    }

    @Override
    public FraudCaseRecommendation analyze(FraudCaseContext ctx) {
        String system = prompts.systemPrompt();
        return runner.run(ctx, userPrompt -> analysisClient.prompt()
                .system(s -> s.text("{system}").param("system", system))
                .user(u -> u.text("{prompt}").param("prompt", userPrompt))
                .tools(toolAdapter)
                .call().content());
    }

    @Override
    public String answer(String caseId, String caseContext, String message) {
        String system = prompts.chatSystemPrompt(caseContext);
        return chatClient.prompt()
                .system(s -> s.text("{system}").param("system", system))
                .user(u -> u.text("{message}").param("message", message))
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, caseId))
                .call().content();
    }
}
