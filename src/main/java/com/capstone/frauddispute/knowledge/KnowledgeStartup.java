package com.capstone.frauddispute.knowledge;

import com.capstone.frauddispute.config.CapstoneProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class KnowledgeStartup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeStartup.class);

    private final PolicyKnowledgeService knowledge;
    private final CapstoneProperties props;

    public KnowledgeStartup(PolicyKnowledgeService knowledge, CapstoneProperties props) {
        this.knowledge = knowledge;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!props.knowledge().ingestOnStartup()) {
            return;
        }
        try {
            knowledge.rebuild();
        } catch (RuntimeException e) {
            log.warn("Policy ingestion skipped at startup (embedding service unavailable?). Call POST /api/knowledge/ingest later. Cause: {}", e.toString());
        }
    }
}
