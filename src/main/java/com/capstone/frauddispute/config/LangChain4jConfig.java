package com.capstone.frauddispute.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LangChain4jConfig {

    @Bean
    ChatModel langChain4jChatModel(CapstoneProperties props) {
        var llm = props.llm();
        var builder = OpenAiChatModel.builder()
                .baseUrl(llm.baseUrl().replaceAll("/+$", "") + llm.langchain4jBasePath())
                .apiKey(llm.apiKey())
                .modelName(llm.modelName())
                .timeout(Duration.ofSeconds(llm.timeoutSeconds()))
                .maxRetries(0);
        if (llm.temperature() != null) {
            builder.temperature(llm.temperature());
        }
        return builder.build();
    }
}
