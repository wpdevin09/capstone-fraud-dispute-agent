package com.capstone.frauddispute.knowledge;

import com.capstone.frauddispute.config.CapstoneProperties;
import com.capstone.frauddispute.domain.RetrievedChunk;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

@Service
public class PolicyKnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(PolicyKnowledgeService.class);

    private final VectorStore vectorStore;
    private final PolicyChunker chunker;
    private final CapstoneProperties props;
    private final Clock clock;
    private final Map<String, List<String>> idsByDocument = new ConcurrentHashMap<>();
    private final Map<String, String> versionByDocument = new ConcurrentHashMap<>();
    private volatile Instant lastIngestedAt;

    public PolicyKnowledgeService(VectorStore vectorStore, PolicyChunker chunker, CapstoneProperties props, Clock clock) {
        this.vectorStore = vectorStore;
        this.chunker = chunker;
        this.props = props;
        this.clock = clock;
    }

    public IngestReport rebuild() {
        List<PolicySource> sources = loadSources();
        synchronized (this) {
            idsByDocument.values().forEach(ids -> vectorStore.delete(ids));
            idsByDocument.clear();
            versionByDocument.clear();
            return ingest(sources);
        }
    }

    public synchronized IngestReport ingest(List<PolicySource> sources) {
        Instant now = Instant.now(clock);
        int chunkCount = 0;
        List<String> documents = new ArrayList<>();
        for (PolicySource source : sources) {
            List<PolicyChunk> chunks = chunker.chunk(source);
            if (chunks.isEmpty()) {
                continue;
            }
            String docId = chunks.get(0).documentId();
            List<String> old = idsByDocument.remove(docId);
            if (old != null) {
                vectorStore.delete(old);
            }
            List<Document> docs = chunks.stream().map(c -> toDocument(c, now)).toList();
            vectorStore.add(docs);
            idsByDocument.put(docId, docs.stream().map(Document::getId).toList());
            versionByDocument.put(docId, chunks.get(0).version());
            chunkCount += chunks.size();
            documents.add(docId + "@" + chunks.get(0).version());
        }
        lastIngestedAt = now;
        log.info("Ingested {} document(s), {} chunk(s)", documents.size(), chunkCount);
        return new IngestReport(documents, chunkCount, now);
    }

    public List<RetrievedChunk> search(String query) {
        SearchRequest request = SearchRequest.builder().query(query).topK(props.retrieval().topK())
                .similarityThreshold(props.retrieval().similarityThreshold()).build();
        List<Document> hits = vectorStore.similaritySearch(request);
        List<RetrievedChunk> out = new ArrayList<>();
        for (Document d : hits == null ? List.<Document>of() : hits) {
            Map<String, Object> m = d.getMetadata();
            out.add(new RetrievedChunk(str(m, "chunkId"), str(m, "documentId"), str(m, "version"), str(m, "source"), str(m, "section"), d.getText(),
                    d.getScore() == null ? 0 : d.getScore()));
        }
        out.sort((a, b) -> Double.compare(b.score(), a.score()));
        return out;
    }

    public Map<String, String> indexedDocuments() {
        return new HashMap<>(versionByDocument);
    }

    public Instant lastIngestedAt() {
        return lastIngestedAt;
    }

    private Document toDocument(PolicyChunk c, Instant now) {
        Map<String, Object> meta = new HashMap<>();
        meta.put("chunkId", c.chunkId());
        meta.put("documentId", c.documentId());
        meta.put("version", c.version());
        meta.put("source", c.source());
        meta.put("section", c.section());
        meta.put("title", c.title());
        meta.put("status", c.header().getOrDefault("status", ""));
        meta.put("owner", c.header().getOrDefault("owner", ""));
        meta.put("effectiveDate", c.header().getOrDefault("effectiveDate", ""));
        meta.put("ingestedAt", now.toString());
        return new Document(c.chunkId(), c.title() + "\n" + c.text(), meta);
    }

    private List<PolicySource> loadSources() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(props.knowledge().location());
            List<PolicySource> out = new ArrayList<>();
            for (Resource r : resources) {
                out.add(new PolicySource(r.getFilename(), new String(r.getInputStream().readAllBytes(), StandardCharsets.UTF_8)));
            }
            out.sort((a, b) -> a.filename().compareTo(b.filename()));
            return out;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read policy documents from " + props.knowledge().location(), e);
        }
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : v.toString();
    }

    public record IngestReport(List<String> documents, int chunks, Instant ingestedAt) {
    }
}
