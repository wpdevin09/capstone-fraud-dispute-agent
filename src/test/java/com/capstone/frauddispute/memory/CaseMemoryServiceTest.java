package com.capstone.frauddispute.memory;

import static org.assertj.core.api.Assertions.assertThat;

import com.capstone.frauddispute.support.TestProps;
import dev.langchain4j.data.message.UserMessage;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;

class CaseMemoryServiceTest {

    @Test
    void springAiMemoryIsIsolatedPerCase() {
        var m = new CaseMemoryService(TestProps.defaults(), Clock.systemUTC());
        m.springAiMemory().add("CASE-A", new org.springframework.ai.chat.messages.UserMessage("secret codeword mango"));
        assertThat(m.springAiMessages("CASE-A")).hasSize(1);
        assertThat(m.springAiMessages("CASE-B")).isEmpty();
    }

    @Test
    void langChain4jMemoryIsIsolatedPerCase() {
        var m = new CaseMemoryService(TestProps.defaults(), Clock.systemUTC());
        m.langChain4jProvider().get("CASE-A").add(UserMessage.from("secret codeword mango"));
        assertThat(m.langChain4jMessages("CASE-A")).hasSize(1);
        assertThat(m.langChain4jMessages("CASE-B")).isEmpty();
    }

    @Test
    void windowIsBounded() {
        var m = new CaseMemoryService(TestProps.defaults(), Clock.systemUTC());
        for (int i = 0; i < 40; i++) {
            m.springAiMemory().add("CASE-A", new AssistantMessage("m" + i));
        }
        assertThat(m.springAiMessages("CASE-A")).hasSizeLessThanOrEqualTo(20);
    }

    @Test
    void expiredMemoryIsClearedOnNextAccess() {
        MutableClock clock = new MutableClock();
        var m = new CaseMemoryService(TestProps.defaults(), clock);
        m.touch("CASE-A");
        m.springAiMemory().add("CASE-A", new AssistantMessage("old"));
        clock.advance(Duration.ofHours(25));
        m.touch("CASE-A");
        assertThat(m.springAiMessages("CASE-A")).isEmpty();
    }

    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-01T00:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        public Instant instant() {
            return now;
        }
    }
}
