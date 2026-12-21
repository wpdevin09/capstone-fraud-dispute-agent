package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.FraudCaseContext;
import com.capstone.frauddispute.domain.FraudCaseRecommendation;
import com.capstone.frauddispute.domain.ProcessorMode;
import com.capstone.frauddispute.memory.CaseMemoryService;
import com.capstone.frauddispute.tools.LangChain4jToolAdapter;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import org.springframework.stereotype.Component;

@Component
public class LangChain4jFraudCaseAgent implements FraudCaseProcessor, CaseChatResponder {

    interface AnalysisAssistant {
        @SystemMessage(fromResource = "prompts/system-v1.txt")
        String analyze(@UserMessage String prompt);
    }

    interface ChatAssistant {
        @SystemMessage(fromResource = "prompts/chat-system-v1.txt")
        String chat(@MemoryId String caseId, @V("caseContext") String caseContext, @UserMessage String message);
    }

    private final AnalysisAssistant analysisAssistant;
    private final ChatAssistant chatAssistant;
    private final LlmAnalysisRunner runner;

    public LangChain4jFraudCaseAgent(ChatModel chatModel, LangChain4jToolAdapter toolAdapter, LlmAnalysisRunner runner, CaseMemoryService memory) {
        this.analysisAssistant = AiServices.builder(AnalysisAssistant.class).chatModel(chatModel).tools(toolAdapter).build();
        this.chatAssistant = AiServices.builder(ChatAssistant.class).chatModel(chatModel).chatMemoryProvider(memory.langChain4jProvider()).build();
        this.runner = runner;
    }

    @Override
    public ProcessorMode mode() {
        return ProcessorMode.LLM_LANGCHAIN4J;
    }

    @Override
    public FraudCaseRecommendation analyze(FraudCaseContext ctx) {
        return runner.run(ctx, analysisAssistant::analyze);
    }

    @Override
    public String answer(String caseId, String caseContext, String message) {
        return chatAssistant.chat(caseId, caseContext, message);
    }
}
