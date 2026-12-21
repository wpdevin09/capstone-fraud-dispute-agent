package com.capstone.frauddispute.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.capstone.frauddispute.domain.RetrievedChunk;
import com.capstone.frauddispute.support.TestProps;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.SimpleVectorStore;

class PolicyKnowledgeServiceTest {

    private PolicyKnowledgeService service;

    @BeforeEach
    void setUp() {
        service = new PolicyKnowledgeService(SimpleVectorStore.builder(new LocalHashEmbeddingModel()).build(), new PolicyChunker(), TestProps.defaults(), Clock.systemUTC());
        service.rebuild();
    }

    @Test
    void ingestsSixDocumentsWithMetadata() {
        assertThat(service.indexedDocuments()).hasSize(6).containsEntry("BFS-CARD-DISPUTE-001", "1.0");
    }

    @Test
    void retrievesRelevantSectionWithSourceAndScore() {
        List<RetrievedChunk> hits = service.search("unrecognised card-not-present transaction new device geographic anomaly fraud investigation");
        assertThat(hits).isNotEmpty();
        RetrievedChunk top = hits.get(0);
        assertThat(top.chunkId()).isEqualTo("cdp-032");
        assertThat(top.source()).isEqualTo("card-dispute-procedure.md");
        assertThat(top.section()).isEqualTo("3.2");
        assertThat(top.version()).isEqualTo("1.0");
        assertThat(top.score()).isBetween(0.15, 1.0);
        assertThat(hits.size()).isLessThanOrEqualTo(4);
    }

    @Test
    void relevantQueriesFindExpectedDocuments() {
        assertThat(service.search("duplicate transaction fingerprint same merchant amount payment operations").get(0).documentId()).isEqualTo("BFS-DUPLICATE-001");
        assertThat(service.search("recognised merchant goods not received cancellation merchant dispute").get(0).documentId()).isEqualTo("BFS-MERCHANT-DISPUTE-001");
        assertThat(service.search("target handling time queue service level high risk").get(0).documentId()).isEqualTo("BFS-SLA-001");
    }

    @Test
    void irrelevantQueryAbstains() {
        assertThat(service.search("banana smoothie recipe with mango and yoghurt")).isEmpty();
    }

    @Test
    void staleDocumentVersionIsReplaced() {
        String v1 = "documentId: DOC-TEST-1\nchunkPrefix: tst\nversion: 1.0\nowner: x\n\n## 1.1 Zebra handling\nZebra crossing procedure for the zebra herd and zebra stripes.\n";
        String v2 = "documentId: DOC-TEST-1\nchunkPrefix: tst\nversion: 2.0\nowner: x\n\n## 1.1 Giraffe handling\nGiraffe feeding procedure for the giraffe herd and giraffe necks.\n";
        service.ingest(List.of(new PolicySource("test.md", v1)));
        assertThat(service.search("zebra crossing zebra stripes")).extracting(RetrievedChunk::chunkId).contains("tst-011");
        service.ingest(List.of(new PolicySource("test.md", v2)));
        assertThat(service.search("zebra crossing zebra stripes")).extracting(RetrievedChunk::chunkId).doesNotContain("tst-011");
        List<RetrievedChunk> giraffe = service.search("giraffe feeding giraffe necks");
        assertThat(giraffe.get(0).version()).isEqualTo("2.0");
        assertThat(service.indexedDocuments()).containsEntry("DOC-TEST-1", "2.0");
    }

    @Test
    void documentsWithoutRequiredHeaderAreRejected() {
        assertThatThrownBy(() -> service.ingest(List.of(new PolicySource("bad.md", "## 1.1 Title\nbody text here\n")))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chunkIdsAreStable() {
        assertThat(PolicyChunker.code("3.2")).isEqualTo("032");
        assertThat(PolicyChunker.code("1.1")).isEqualTo("011");
        assertThat(PolicyChunker.code("12")).isEqualTo("120");
    }
}
