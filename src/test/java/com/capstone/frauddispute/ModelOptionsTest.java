package com.capstone.frauddispute;

import static org.assertj.core.api.Assertions.assertThat;

import com.capstone.frauddispute.support.AbstractApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;

class ModelOptionsTest extends AbstractApiTest {

    @Autowired
    OpenAiChatModel model;

    @Test
    void temperatureIsNotSentUnlessConfigured() {
        assertThat(((OpenAiChatOptions) model.getDefaultOptions()).getTemperature()).isNull();
        assertThat(((OpenAiChatOptions) model.getDefaultOptions()).getModel()).isNotBlank();
    }
}
