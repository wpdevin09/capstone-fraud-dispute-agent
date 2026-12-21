package com.capstone.frauddispute.support;

import com.capstone.frauddispute.domain.RetrievedChunk;
import com.capstone.frauddispute.tools.AnalysisSessions;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.DefaultToolCallingChatOptions;

public final class StubModels {
    private StubModels() {
    }

    public static String validJson(String caseId, String classification, String route, String risk, boolean humanReview) {
        List<RetrievedChunk> chunks = AnalysisSessions.require().chunks();
        String citations = chunks.isEmpty() ? "[]" : "[{\"source\":\"%s\",\"section\":\"%s\",\"chunkId\":\"%s\"}]".formatted(chunks.get(0).source(), chunks.get(0).section(), chunks.get(0).chunkId());
        return """
                Here is the result:
                ```json
                {"caseId":"%s","classification":"%s","riskLevel":"%s","recommendedRoute":"%s","confidence":0.8,"humanReviewRequired":%s,
                 "evidenceSummary":["new device","geo anomaly"],"policyCitations":%s,"missingInformation":["authentication challenge outcome"],
                 "rulesFired":[],"toolTraceIds":[],"rationale":"Route for human review per cited procedure; no automated action taken."}
                ```
                """.formatted(caseId, classification, risk, route, humanReview, citations);
    }

    public static class SpringAi implements ChatModel {
        public volatile Function<Prompt, String> script = p -> "{}";
        public final List<List<String>> seenMessages = new ArrayList<>();
        public volatile int calls;

        @Override
        public org.springframework.ai.chat.model.ChatResponse call(Prompt prompt) {
            calls++;
            seenMessages.add(prompt.getInstructions().stream().map(Message::getText).toList());
            return new org.springframework.ai.chat.model.ChatResponse(List.of(new Generation(new AssistantMessage(script.apply(prompt)))));
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return DefaultToolCallingChatOptions.builder().build();
        }
    }

    public static class LangChain4j implements dev.langchain4j.model.chat.ChatModel {
        public volatile Function<ChatRequest, String> script = r -> "{}";
        public final List<List<String>> seenMessages = new ArrayList<>();
        public volatile int calls;

        @Override
        public ChatResponse doChat(ChatRequest request) {
            calls++;
            seenMessages.add(request.messages().stream().map(Object::toString).toList());
            return ChatResponse.builder().aiMessage(AiMessage.from(script.apply(request))).build();
        }
    }
}
