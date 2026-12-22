package com.capstone.frauddispute.config;

import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class SpringAiOptionsConfig {

    @Bean
    static BeanPostProcessor openAiTemperaturePostProcessor(Environment env) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof OpenAiChatModel model && model.getDefaultOptions() instanceof OpenAiChatOptions defaults) {
                    OpenAiChatOptions options = defaults.copy();
                    options.setTemperature(env.getProperty("capstone.llm.temperature", Double.class));
                    return model.mutate().defaultOptions(options).build();
                }
                return bean;
            }
        };
    }
}
