package com.capstone.frauddispute.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class StubModelConfig {

    @Bean
    @Primary
    StubModels.SpringAi stubSpringAiChatModel() {
        return new StubModels.SpringAi();
    }

    @Bean
    @Primary
    StubModels.LangChain4j stubLangChain4jChatModel() {
        return new StubModels.LangChain4j();
    }
}
