package com.capstone.frauddispute.api;

import com.capstone.frauddispute.api.ApiDtos.SearchHit;
import com.capstone.frauddispute.application.Exceptions.ServiceUnavailableException;
import com.capstone.frauddispute.audit.AuditService;
import com.capstone.frauddispute.knowledge.PolicyKnowledgeService;
import com.capstone.frauddispute.knowledge.PolicyKnowledgeService.IngestReport;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeController.class);

    private final PolicyKnowledgeService knowledge;

    public KnowledgeController(PolicyKnowledgeService knowledge) {
        this.knowledge = knowledge;
    }

    @PostMapping("/ingest")
    public IngestReport ingest() {
        try {
            return knowledge.rebuild();
        } catch (RuntimeException e) {
            log.warn("Ingestion failed: {}", e.toString());
            throw new ServiceUnavailableException("Policy ingestion failed. Check that the embedding service (Ollama with nomic-embed-text) is running.");
        }
    }

    @GetMapping("/search")
    public List<SearchHit> search(@RequestParam("q") String query) {
        try {
            return knowledge.search(query).stream().map(c -> new SearchHit(c.chunkId(), c.documentId(), c.version(), c.source(), c.section(), c.score(), c.text())).toList();
        } catch (RuntimeException e) {
            log.warn("Search failed: {}", e.toString());
            throw new ServiceUnavailableException("Policy search failed. Check that the embedding service is running.");
        }
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("documents", knowledge.indexedDocuments(), "lastIngestedAt", String.valueOf(knowledge.lastIngestedAt()));
    }
}
