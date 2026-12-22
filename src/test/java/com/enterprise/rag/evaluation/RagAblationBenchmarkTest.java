package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.retrieval.*;
import java.util.*;
import com.enterprise.rag.service.SemanticSearchService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Tag("benchmark")
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="rag.benchmark", matches="true")
class RagAblationBenchmarkTest {
    @Autowired SemanticSearchService search;
    @Autowired RetrievalReranker reranker;
    @Autowired JdbcTemplate jdbc;
    @Test void regressionAndDevelopment() {
        assertEquals(4L, jdbc.queryForObject("select count(*) from documents", Long.class).longValue());
        assertEquals(4L, jdbc.queryForObject("select count(*) from documents where status='COMPLETED'", Long.class).longValue());
        assertEquals(29L, jdbc.queryForObject("select count(*) from document_chunks where embedding is not null", Long.class).longValue());
        assertEquals(29L, jdbc.queryForObject("select count(*) from document_chunks", Long.class).longValue());
        assertEquals(25L, jdbc.queryForObject("select count(*) from document_chunks where embedding is not null and metadata->>'sectionHeading' is distinct from 'Document Metadata'", Long.class).longValue());
        var provider = new BaselineRetrievalSelector(search);
        var runner = new RetrievalBenchmarkRunner(new GoldenDatasetLoader(), new RetrievalEvaluator(provider));
        for (var split : List.of(EvaluationSplit.REGRESSION, EvaluationSplit.DEVELOPMENT)) {
            var results = runner.runAblation(split, provider, reranker);
            assertEquals(5, results.size());
            int count = split == EvaluationSplit.REGRESSION ? 10 : 22;
            for (var result : results) {
                assertEquals(count, result.questions().size());
                for (int i = 0; i < count; i++) {
                    var q = result.questions().get(i);
                    assertSame(results.getFirst().questions().get(i).pool(), q.pool());
                    assertEquals(q.pool().acceptedCandidates(), q.outcome().acceptedCandidates());
                    assertTrue(q.outcome().selectedCount() <= 3);
                }
            }
            System.out.println(AblationBenchmarkReporter.report(results));
        }
    }
}
