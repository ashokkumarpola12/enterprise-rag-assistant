
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.service.SemanticSearchService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RetrievalBenchmarkReporterTest {

    private static final int TOP_K = 3;

    private static final double MAX_DISTANCE = 0.40;

    private static final String PAYMENTS =
            "01-payments-high-latency.md";

    private static final String AUTH =
            "02-auth-login-failures.md";

    private GoldenDatasetLoader datasetLoader;

    private SemanticSearchService semanticSearchService;

    private RetrievalBenchmarkRunner runner;

    @BeforeEach
    void setUp() {

        datasetLoader = mock(GoldenDatasetLoader.class);

        semanticSearchService =
                mock(SemanticSearchService.class);

        BaselineRetrievalSelector selector =
                new BaselineRetrievalSelector(
                        semanticSearchService
                );

        RetrievalEvaluator evaluator =
                new RetrievalEvaluator(selector);

        runner = new RetrievalBenchmarkRunner(
                datasetLoader,
                evaluator
        );
    }

    private GoldenEvaluationCase createCase(
            String caseId,
            String question,
            Answerability answerability
    ) {

        List<ExpectedDocument> expectedDocuments =
                answerability == Answerability.UNANSWERABLE
                        ? List.of()
                        : List.of(
                        new ExpectedDocument(
                                PAYMENTS,
                                "Diagnosis",
                                List.of(
                                        "Diagnosis",
                                        "Symptoms"
                                )
                        )
                );

        return new GoldenEvaluationCase(
                caseId,
                EvaluationSplit.DEVELOPMENT,
                "diagnosis",
                question,
                answerability != Answerability.UNANSWERABLE,
                answerability,
                null,
                expectedDocuments,
                List.of("Sample required fact"),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                "Sample expected behavior",
                List.of(),
                "pending",
                null
        );
    }

    private SemanticSearchResponse createChunk(
            String filename,
            String sectionHeading,
            double distance
    ) {

        return new SemanticSearchResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                3,
                "Sample chunk content",
                distance,
                filename,
                "Sample document title",
                sectionHeading
        );
    }

    private void mockSearch(
            GoldenEvaluationCase testCase,
            List<SemanticSearchResponse> chunks
    ) {

        when(semanticSearchService.search(
                testCase.question(),
                TOP_K
        )).thenReturn(chunks);
    }

    private String generateReport(
            GoldenEvaluationCase... testCases
    ) {

        when(datasetLoader.loadBySplit(
                EvaluationSplit.DEVELOPMENT
        )).thenReturn(List.of(testCases));

        RetrievalBenchmarkResult result = runner.run(
                EvaluationSplit.DEVELOPMENT,
                TOP_K,
                MAX_DISTANCE
        );

        return RetrievalBenchmarkReporter.generateReport(result);
    }

    private String singleQuestionReport(
            List<SemanticSearchResponse> chunks
    ) {

        GoldenEvaluationCase testCase = createCase(
                "dev-01",
                "How do I diagnose payments latency?",
                Answerability.ANSWERABLE
        );

        mockSearch(testCase, chunks);

        return generateReport(testCase);
    }


    @Test
    void shouldDisplayBenchmarkConfiguration() {

        String report = singleQuestionReport(List.of());

        assertTrue(report.contains(
                "RETRIEVAL BENCHMARK CONFIGURATION"
        ));

        assertTrue(report.contains(
                "Evaluation split: DEVELOPMENT"
        ));

        assertTrue(report.contains(
                "Retrieval strategy: SEMANTIC_BASELINE"
        ));

        assertTrue(report.contains("Top K: 3"));

        assertTrue(report.contains(
                "Maximum cosine distance: 0.400000"
        ));

        assertTrue(report.contains("Total questions: 1"));
    }


    @Test
    void shouldDisplayDatasetDistribution() {

        GoldenEvaluationCase first = createCase(
                "dev-01",
                "Answerable question",
                Answerability.ANSWERABLE
        );

        GoldenEvaluationCase second = createCase(
                "dev-02",
                "Partially answerable question",
                Answerability.PARTIALLY_ANSWERABLE
        );

        GoldenEvaluationCase third = createCase(
                "dev-03",
                "Unanswerable question",
                Answerability.UNANSWERABLE
        );

        mockSearch(first, List.of());
        mockSearch(second, List.of());
        mockSearch(third, List.of());

        String report = generateReport(
                first,
                second,
                third
        );

        assertTrue(report.contains("DATASET DISTRIBUTION"));

        assertTrue(report.contains(
                "Answerable questions: 1"
        ));

        assertTrue(report.contains(
                "Partially answerable questions: 1"
        ));

        assertTrue(report.contains(
                "Unanswerable questions: 1"
        ));

        assertTrue(report.contains(
                "Quality applicable questions: 2"
        ));

        assertTrue(report.contains(
                "Expected acceptance questions: 2"
        ));

        assertTrue(report.contains(
                "Expected rejection questions: 1"
        ));
    }


    @Test
    void shouldDisplayIndividualQuestionDetails() {

        String report = singleQuestionReport(List.of());

        assertTrue(report.contains(
                "INDIVIDUAL QUESTION EVALUATION"
        ));

        assertTrue(report.contains("QUESTION 1 OF 1"));

        assertTrue(report.contains("Case ID: dev-01"));

        assertTrue(report.contains("Category: diagnosis"));

        assertTrue(report.contains(
                "Question: How do I diagnose payments latency?"
        ));

        assertTrue(report.contains(
                "Answerability: ANSWERABLE"
        ));

        assertTrue(report.contains(
                "Rejection outcome: FALSE_REJECTION"
        ));
    }


    @Test
    void shouldDisplayExpectedSections() {

        String report = singleQuestionReport(List.of());

        assertTrue(report.contains(
                "Expected relevant sections:\n"
                        + "  - " + PAYMENTS + " | Diagnosis\n"
                        + "  - " + PAYMENTS + " | Symptoms\n"
        ));

        assertTrue(report.contains(
                "Expected primary sections:\n"
                        + "  - " + PAYMENTS + " | Diagnosis\n"
        ));
    }

    @Test
    void shouldClassifyRetrievedChunkRelevance() {

        String firstReport = singleQuestionReport(
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        ),
                        createChunk(
                                PAYMENTS,
                                "Symptoms",
                                0.25
                        ),
                        createChunk(
                                PAYMENTS,
                                "Prevention",
                                0.30
                        )
                )
        );

        assertTrue(firstReport.contains(
                "Relevance: PRIMARY_SECTION"
        ));

        assertTrue(firstReport.contains(
                "Relevance: RELEVANT_SECTION"
        ));

        assertTrue(firstReport.contains(
                "Relevance: UNEXPECTED_SECTION"
        ));

        String secondReport = singleQuestionReport(
                List.of(
                        createChunk(
                                AUTH,
                                "Diagnosis",
                                0.20
                        )
                )
        );

        assertTrue(secondReport.contains(
                "Relevance: UNEXPECTED_DOCUMENT"
        ));
    }

    @Test
    void shouldDistinguishSelectedAndFilteredChunks() {

        SemanticSearchResponse selected = createChunk(
                PAYMENTS,
                "Diagnosis",
                0.20
        );

        SemanticSearchResponse boundary = createChunk(
                PAYMENTS,
                "Symptoms",
                0.40
        );

        SemanticSearchResponse filtered = createChunk(
                AUTH,
                "Diagnosis",
                0.45
        );

        String report = singleQuestionReport(
                List.of(selected, boundary, filtered)
        );

        assertTrue(report.contains("RAW RETRIEVAL RANKING"));

        assertTrue(report.contains(
                "SELECTED RETRIEVAL RANKING"
        ));

        assertTrue(report.contains("Raw retrieved chunks: 3"));
        assertTrue(report.contains("Selected chunks: 2"));
        assertTrue(report.contains("Filtered chunks: 1"));

        assertTrue(report.contains(
                "Cosine distance: 0.450000\n"
                        + "    Relevance: UNEXPECTED_DOCUMENT\n"
                        + "    Selection: FILTERED"
        ));

        assertTrue(report.contains(
                "Cosine distance: 0.400000\n"
                        + "    Relevance: RELEVANT_SECTION\n"
                        + "    Selection: SELECTED"
        ));

        String selectedRanking = report.substring(
                report.indexOf("SELECTED RETRIEVAL RANKING"),
                report.indexOf("QUESTION METRICS")
        );

        assertTrue(selectedRanking.contains(
                selected.id().toString()
        ));

        assertTrue(selectedRanking.contains(
                boundary.id().toString()
        ));

        assertFalse(selectedRanking.contains(
                filtered.id().toString()
        ));
    }

    @Test
    void shouldDisplayEmptyRetrievalResults() {

        String report = singleQuestionReport(List.of());

        assertTrue(report.contains(
                "RAW RETRIEVAL RANKING\n"
                        + "  No chunks retrieved\n"
        ));

        assertTrue(report.contains(
                "SELECTED RETRIEVAL RANKING\n"
                        + "  No chunks retrieved\n"
        ));

        assertTrue(report.contains("Raw retrieved chunks: 0"));

        assertTrue(report.contains("Selected chunks: 0"));

        assertTrue(report.contains("Filtered chunks: 0"));
    }

    @Test
    void shouldDisplayIndividualAndAggregateMetrics() {

        String report = singleQuestionReport(
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        ),
                        createChunk(
                                PAYMENTS,
                                "Symptoms",
                                0.25
                        ),
                        createChunk(
                                AUTH,
                                "Diagnosis",
                                0.30
                        )
                )
        );

        assertTrue(report.contains("QUESTION METRICS"));

        assertTrue(report.contains(
                "Precision@K: 66.67%"
        ));

        assertTrue(report.contains(
                "Recall@K: 100.00%"
        ));

        assertTrue(report.contains(
                "Reciprocal rank@K: 1.000000"
        ));

        assertTrue(report.contains(
                "Primary section accuracy@1: 100.00%"
        ));

        assertTrue(report.contains(
                "Document coverage@K: 100.00%"
        ));

        assertTrue(report.contains(
                "Primary section coverage@K: 100.00%"
        ));

        assertTrue(report.contains(
                "Document contamination ratio@K: 33.33%"
        ));

        assertTrue(report.contains(
                "Section contamination ratio@K: 33.33%"
        ));

        assertTrue(report.contains(
                "Document contaminated: true"
        ));

        assertTrue(report.contains(
                "AGGREGATE BENCHMARK SUMMARY"
        ));

        assertTrue(report.contains(
                "Mean Precision@K: 66.67%"
        ));

        assertTrue(report.contains(
                "Mean Recall@K: 100.00%"
        ));

        assertTrue(report.contains(
                "MRR@K: 1.000000"
        ));

        assertTrue(report.contains(
                "Document contamination rate: 100.00%"
        ));

        assertTrue(report.contains(
                "Correct acceptance rate: 100.00%"
        ));
    }

    @Test
    void shouldDisplayNotApplicableMetrics() {

        GoldenEvaluationCase testCase = createCase(
                "dev-01",
                "What is the travel reimbursement policy?",
                Answerability.UNANSWERABLE
        );

        mockSearch(
                testCase,
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        )
                )
        );

        String report = generateReport(testCase);

        assertTrue(report.contains(
                "Answerability: UNANSWERABLE"
        ));

        assertTrue(report.contains(
                "Rejection outcome: FALSE_ACCEPTANCE"
        ));

        assertTrue(report.contains(
                "Relevance: NOT_APPLICABLE"
        ));

        assertTrue(report.contains("Precision@K: N/A"));
        assertTrue(report.contains("Recall@K: N/A"));
        assertTrue(report.contains("Reciprocal rank@K: N/A"));

        assertTrue(report.contains(
                "Primary section accuracy@1: N/A"
        ));

        assertTrue(report.contains(
                "Document coverage@K: N/A"
        ));

        assertTrue(report.contains(
                "Primary section coverage@K: N/A"
        ));

        assertTrue(report.contains(
                "Document contamination ratio@K: N/A"
        ));

        assertTrue(report.contains(
                "Section contamination ratio@K: N/A"
        ));

        assertTrue(report.contains(
                "Document contaminated: N/A"
        ));

        assertTrue(report.contains(
                "Mean Precision@K: N/A"
        ));

        assertTrue(report.contains(
                "Document contamination rate: N/A"
        ));

        assertTrue(report.contains(
                "Correct acceptance rate: N/A"
        ));

        assertTrue(report.contains(
                "False acceptance rate: 100.00%"
        ));

        assertFalse(report.contains("NaN"));
    }

    @Test
    void shouldDisplayFailureDiagnostics() {

        GoldenEvaluationCase first = createCase(
                "dev-01",
                "Answerable but rejected",
                Answerability.ANSWERABLE
        );

        GoldenEvaluationCase second = createCase(
                "dev-02",
                "Unanswerable but accepted",
                Answerability.UNANSWERABLE
        );

        GoldenEvaluationCase third = createCase(
                "dev-03",
                "Contaminated retrieval",
                Answerability.ANSWERABLE
        );

        mockSearch(first, List.of());

        mockSearch(
                second,
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        )
                )
        );

        mockSearch(
                third,
                List.of(
                        createChunk(
                                AUTH,
                                "Diagnosis",
                                0.20
                        ),
                        createChunk(
                                PAYMENTS,
                                "Symptoms",
                                0.30
                        )
                )
        );

        String report = generateReport(
                first,
                second,
                third
        );

        assertTrue(report.contains("FAILURE DIAGNOSTICS"));

        assertTrue(report.contains(
                "FALSE REJECTIONS (1)\n"
                        + "  - dev-01 | Answerable but rejected"
        ));

        assertTrue(report.contains(
                "FALSE ACCEPTANCES (1)\n"
                        + "  - dev-02 | Unanswerable but accepted"
        ));

        assertTrue(report.contains(
                "DOCUMENT CONTAMINATION (1)\n"
                        + "  - dev-03 | Contaminated retrieval"
        ));

        assertTrue(report.contains(
                "INCOMPLETE PRIMARY SECTION COVERAGE (2)\n"
                        + "  - dev-01 | Answerable but rejected\n"
                        + "  - dev-03 | Contaminated retrieval"
        ));

        assertTrue(report.contains(
                "INCORRECT OR MISSING TOP-RANKED PRIMARY SECTION (2)\n"
                        + "  - dev-01 | Answerable but rejected\n"
                        + "  - dev-03 | Contaminated retrieval"
        ));
    }

    @Test
    void shouldPreserveQuestionOrder() {

        GoldenEvaluationCase first = createCase(
                "dev-01",
                "First question",
                Answerability.ANSWERABLE
        );

        GoldenEvaluationCase second = createCase(
                "dev-02",
                "Second question",
                Answerability.ANSWERABLE
        );

        GoldenEvaluationCase third = createCase(
                "dev-03",
                "Third question",
                Answerability.ANSWERABLE
        );

        mockSearch(first, List.of());
        mockSearch(second, List.of());
        mockSearch(third, List.of());

        String report = generateReport(
                first,
                second,
                third
        );

        int firstIndex = report.indexOf("Case ID: dev-01");

        int secondIndex = report.indexOf("Case ID: dev-02");

        int thirdIndex = report.indexOf("Case ID: dev-03");

        assertTrue(firstIndex >= 0);

        assertTrue(secondIndex > firstIndex);

        assertTrue(thirdIndex > secondIndex);

        assertTrue(report.contains("QUESTION 1 OF 3"));
        assertTrue(report.contains("QUESTION 2 OF 3"));
        assertTrue(report.contains("QUESTION 3 OF 3"));
    }

    @Test
    void shouldRejectNullBenchmarkResult() {

        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> RetrievalBenchmarkReporter
                        .generateReport(null)
        );

        assertEquals(
                "Benchmark result must not be null",
                exception.getMessage()
        );
    }

}
