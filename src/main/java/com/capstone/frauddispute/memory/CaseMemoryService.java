package com.capstone.frauddispute.memory;

import com.capstone.frauddispute.config.CapstoneProperties;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.store.memory.chat.InMemoryChatMemoryStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;

@Service
public class CaseMemoryService {

    private final org.springframework.ai.chat.memory.ChatMemory springAiMemory;
    private final InMemoryChatMemoryStore langChain4jStore = new InMemoryChatMemoryStore();
    private final ChatMemoryProvider langChain4jProvider;
    private final Map<String, Instant> lastAccess = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock clock;

    public CaseMemoryService(CapstoneProperties props, Clock clock) {
        int max = props.memory().maxMessages();
        this.springAiMemory = org.springframework.ai.chat.memory.MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository()).maxMessages(max).build();
        this.langChain4jProvider = id -> MessageWindowChatMemory.builder().id(id).maxMessages(max).chatMemoryStore(langChain4jStore).build();
        this.ttl = Duration.ofMinutes(props.memory().ttlMinutes());
        this.clock = clock;
    }

    public org.springframework.ai.chat.memory.ChatMemory springAiMemory() {
        return springAiMemory;
    }

    public ChatMemoryProvider langChain4jProvider() {
        return langChain4jProvider;
    }

    public void touch(String caseId) {
        Instant now = Instant.now(clock);
        lastAccess.entrySet().removeIf(e -> {
            boolean expired = Duration.between(e.getValue(), now).compareTo(ttl) > 0 && !e.getKey().equals(caseId);
            if (expired) {
                clear(e.getKey());
            }
            return expired;
        });
        Instant previous = lastAccess.put(caseId, now);
        if (previous != null && Duration.between(previous, now).compareTo(ttl) > 0) {
            clear(caseId);
        }
    }

    public void clear(String caseId) {
        springAiMemory.clear(caseId);
        langChain4jStore.deleteMessages(caseId);
    }

    public List<Message> springAiMessages(String caseId) {
        return springAiMemory.get(caseId);
    }

    public List<ChatMessage> langChain4jMessages(String caseId) {
        return langChain4jStore.getMessages(caseId);
    }
}
