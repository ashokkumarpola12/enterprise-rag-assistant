
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.service.SemanticSearchService;
import com.enterprise.rag.retrieval.QuestionIntent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RetrievalEvaluatorTest {

    private static final String QUESTION =
            "How do I diagnose the incident?";

    private static final String PAYMENTS =
            "01-payments-high-latency.md";

    private static final String POSTGRES =
            "03-postgres-replication-lag.md";

    private static final String AUTH =
            "02-auth-login-failures.md";

    private static final int TOP_K = 3;

    private static final double MAX_DISTANCE = 0.40;

    private static final double DELTA = 0.0001;

    private SemanticSearchService semanticSearchService;

    private RetrievalEvaluator evaluator;

    @BeforeEach
    void setUp() {

        semanticSearchService =
                mock(SemanticSearchService.class);

        BaselineRetrievalSelector selector =
                new BaselineRetrievalSelector(
                        semanticSearchService
                );

        evaluator = new RetrievalEvaluator(selector);
    }


    private GoldenEvaluationCase createCase(
            Answerability answerability,
            List<ExpectedDocument> expectedDocuments
    ) {

        return new GoldenEvaluationCase(
                "test-case-01",
                EvaluationSplit.DEVELOPMENT,
                "diagnosis",
                QUESTION,
                answerability != Answerability.UNANSWERABLE,
                answerability,
                QuestionIntent.DIAGNOSIS,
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
            UUID documentId,
            String filename,
            String sectionHeading,
            int chunkIndex,
            double distance
    ) {

        return new SemanticSearchResponse(
                UUID.randomUUID(),
                documentId,
                chunkIndex,
                "Sample chunk content",
                distance,
                filename,
                "Sample document title",
                sectionHeading
        );
    }

    private ExpectedDocument paymentsDocument() {

        return new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of(
                        "Diagnosis",
                        "Symptoms",
                        "Likely causes"
                )
        );
    }

    private void mockSearch(
            List<SemanticSearchResponse> chunks
    ) {

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(chunks);
    }

    @Test
    void shouldCalculatePerfectSingleDocumentMetrics() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.ANSWERABLE,
                List.of(paymentsDocument())
        );

        UUID documentId = UUID.randomUUID();

        mockSearch(List.of(
                createChunk(
                        documentId, PAYMENTS,
                        "Diagnosis", 3, 0.15
                ),
                createChunk(
                        documentId, PAYMENTS,
                        "Symptoms", 1, 0.20
                ),
                createChunk(
                        documentId, PAYMENTS,
                        "Likely causes", 2, 0.25
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(1.0, result.precisionAtK(), DELTA);
        assertEquals(1.0, result.recallAtK(), DELTA);

        assertEquals(
                1.0, result.reciprocalRankAtK(), DELTA
        );

        assertEquals(
                1.0, result.primarySectionAccuracyAt1(), DELTA
        );

        assertEquals(
                1.0, result.documentCoverageAtK(), DELTA
        );

        assertEquals(
                1.0, result.primarySectionCoverageAtK(), DELTA
        );

        assertEquals(
                0.0, result.documentContaminationRatioAtK(), DELTA
        );

        assertEquals(
                0.0, result.sectionContaminationRatioAtK(), DELTA
        );

        assertFalse(result.documentContaminated());
        assertFalse(result.rejected());
        assertTrue(result.isRetrievalQualityApplicable());

        assertEquals(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                result.rejectionOutcome()
        );
    }


    @Test
    void shouldCalculateMultiDocumentMetricsWithContamination() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.ANSWERABLE,
                List.of(
                        new ExpectedDocument(
                                PAYMENTS,
                                "Diagnosis",
                                List.of("Diagnosis", "Symptoms")
                        ),
                        new ExpectedDocument(
                                POSTGRES,
                                "Diagnosis",
                                List.of("Diagnosis", "Symptoms")
                        )
                )
        );

        mockSearch(List.of(
                createChunk(
                        UUID.randomUUID(), PAYMENTS,
                        "Diagnosis", 3, 0.24
                ),
                createChunk(
                        UUID.randomUUID(), AUTH,
                        "Diagnosis", 3, 0.30
                ),
                createChunk(
                        UUID.randomUUID(), POSTGRES,
                        "Symptoms", 1, 0.35
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(
                2.0 / 3, result.precisionAtK(), DELTA
        );

        assertEquals(0.50, result.recallAtK(), DELTA);

        assertEquals(
                1.0, result.reciprocalRankAtK(), DELTA
        );

        assertEquals(
                1.0, result.primarySectionAccuracyAt1(), DELTA
        );

        assertEquals(
                1.0, result.documentCoverageAtK(), DELTA
        );

        assertEquals(
                0.50, result.primarySectionCoverageAtK(), DELTA
        );

        assertEquals(
                1.0 / 3,
                result.documentContaminationRatioAtK(),
                DELTA
        );

        assertEquals(
                1.0 / 3,
                result.sectionContaminationRatioAtK(),
                DELTA
        );

        assertTrue(result.documentContaminated());

        assertEquals(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                result.rejectionOutcome()
        );
    }


    @Test
    void shouldDistinguishDocumentAndSectionRelevance() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.ANSWERABLE,
                List.of(
                        new ExpectedDocument(
                                PAYMENTS,
                                "Diagnosis",
                                List.of("Diagnosis")
                        )
                )
        );

        mockSearch(List.of(
                createChunk(
                        UUID.randomUUID(), PAYMENTS,
                        "Prevention", 6, 0.20
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(0.0, result.precisionAtK(), DELTA);
        assertEquals(0.0, result.recallAtK(), DELTA);

        assertEquals(
                0.0, result.reciprocalRankAtK(), DELTA
        );

        assertEquals(
                0.0, result.primarySectionAccuracyAt1(), DELTA
        );

        assertEquals(
                1.0, result.documentCoverageAtK(), DELTA
        );

        assertEquals(
                0.0, result.primarySectionCoverageAtK(), DELTA
        );

        assertEquals(
                0.0, result.documentContaminationRatioAtK(), DELTA
        );

        assertEquals(
                1.0, result.sectionContaminationRatioAtK(), DELTA
        );

        assertFalse(result.documentContaminated());

        assertEquals(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                result.rejectionOutcome()
        );
    }


    @Test
    void shouldHandleMultiplePhysicalChunksFromSameSection() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.ANSWERABLE,
                List.of(
                        new ExpectedDocument(
                                PAYMENTS,
                                "Diagnosis",
                                List.of("Diagnosis", "Resolution")
                        )
                )
        );

        UUID documentId = UUID.randomUUID();

        mockSearch(List.of(
                createChunk(
                        documentId, PAYMENTS,
                        "Resolution", 4, 0.15
                ),
                createChunk(
                        documentId, PAYMENTS,
                        "Resolution", 5, 0.20
                ),
                createChunk(
                        documentId, PAYMENTS,
                        "Diagnosis", 3, 0.25
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(3, result.selectedChunkCount());

        assertEquals(1.0, result.precisionAtK(), DELTA);
        assertEquals(1.0, result.recallAtK(), DELTA);

        assertEquals(
                1.0 / 3, result.reciprocalRankAtK(), DELTA
        );

        assertEquals(
                0.0, result.primarySectionAccuracyAt1(), DELTA
        );

        assertEquals(
                1.0, result.primarySectionCoverageAtK(), DELTA
        );

        assertEquals(
                0.0, result.sectionContaminationRatioAtK(), DELTA
        );
    }


    @Test
    void shouldCalculateMetricsUsingOnlySelectedChunks() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.ANSWERABLE,
                List.of(paymentsDocument())
        );

        UUID documentId = UUID.randomUUID();

        mockSearch(List.of(
                createChunk(
                        documentId, PAYMENTS,
                        "Symptoms", 1, 0.20
                ),
                createChunk(
                        documentId, PAYMENTS,
                        "Diagnosis", 3, 0.35
                ),
                createChunk(
                        documentId, PAYMENTS,
                        "Likely causes", 2, 0.45
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(3, result.rawRetrievedCount());
        assertEquals(2, result.selectedChunkCount());

        assertEquals(
                2.0 / 3, result.precisionAtK(), DELTA
        );

        assertEquals(
                2.0 / 3, result.recallAtK(), DELTA
        );

        assertEquals(
                0.50, result.reciprocalRankAtK(), DELTA
        );

        assertEquals(
                0.0, result.primarySectionAccuracyAt1(), DELTA
        );

        assertEquals(
                1.0, result.primarySectionCoverageAtK(), DELTA
        );

        assertEquals(
                0.0, result.sectionContaminationRatioAtK(), DELTA
        );
    }


    @Test
    void shouldClassifyFalseRejectionForAnswerableQuestion() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.ANSWERABLE,
                List.of(paymentsDocument())
        );

        mockSearch(List.of(
                createChunk(
                        UUID.randomUUID(), PAYMENTS,
                        "Diagnosis", 3, 0.50
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(1, result.rawRetrievedCount());
        assertEquals(0, result.selectedChunkCount());

        assertTrue(result.rejected());
        assertTrue(result.isRetrievalQualityApplicable());

        assertEquals(0.0, result.precisionAtK(), DELTA);
        assertEquals(0.0, result.recallAtK(), DELTA);

        assertEquals(
                0.0, result.reciprocalRankAtK(), DELTA
        );

        assertEquals(
                0.0, result.primarySectionAccuracyAt1(), DELTA
        );

        assertEquals(
                0.0, result.documentCoverageAtK(), DELTA
        );

        assertEquals(
                0.0, result.primarySectionCoverageAtK(), DELTA
        );

        assertEquals(
                0.0, result.documentContaminationRatioAtK(), DELTA
        );

        assertEquals(
                0.0, result.sectionContaminationRatioAtK(), DELTA
        );

        assertFalse(result.documentContaminated());

        assertEquals(
                RejectionOutcome.FALSE_REJECTION,
                result.rejectionOutcome()
        );
    }


    @Test
    void shouldEvaluatePartiallyAnswerableQuestion() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.PARTIALLY_ANSWERABLE,
                List.of(paymentsDocument())
        );

        mockSearch(List.of(
                createChunk(
                        UUID.randomUUID(), PAYMENTS,
                        "Diagnosis", 3, 0.20
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertTrue(result.isRetrievalQualityApplicable());
        assertFalse(result.rejected());

        assertEquals(
                1.0 / 3, result.precisionAtK(), DELTA
        );

        assertEquals(
                1.0 / 3, result.recallAtK(), DELTA
        );

        assertEquals(
                1.0, result.reciprocalRankAtK(), DELTA
        );

        assertEquals(
                1.0, result.primarySectionCoverageAtK(), DELTA
        );

        assertEquals(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                result.rejectionOutcome()
        );
    }


    @Test
    void shouldClassifyFalseRejectionForPartialQuestion() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.PARTIALLY_ANSWERABLE,
                List.of(paymentsDocument())
        );

        mockSearch(List.of());

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertTrue(result.isRetrievalQualityApplicable());
        assertTrue(result.rejected());

        assertEquals(0.0, result.precisionAtK(), DELTA);
        assertEquals(0.0, result.recallAtK(), DELTA);

        assertEquals(
                RejectionOutcome.FALSE_REJECTION,
                result.rejectionOutcome()
        );
    }


    private void assertQualityMetricsNotApplicable(
            RetrievalEvaluationResult result
    ) {

        assertFalse(result.isRetrievalQualityApplicable());

        assertTrue(Double.isNaN(result.precisionAtK()));
        assertTrue(Double.isNaN(result.recallAtK()));

        assertTrue(Double.isNaN(
                result.reciprocalRankAtK()
        ));

        assertTrue(Double.isNaN(
                result.primarySectionAccuracyAt1()
        ));

        assertTrue(Double.isNaN(
                result.documentCoverageAtK()
        ));

        assertTrue(Double.isNaN(
                result.primarySectionCoverageAtK()
        ));

        assertTrue(Double.isNaN(
                result.documentContaminationRatioAtK()
        ));

        assertTrue(Double.isNaN(
                result.sectionContaminationRatioAtK()
        ));
    }


    @Test
    void shouldCorrectlyRejectUnanswerableQuestion() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.UNANSWERABLE,
                List.of()
        );

        mockSearch(List.of(
                createChunk(
                        UUID.randomUUID(), PAYMENTS,
                        "Diagnosis", 3, 0.65
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(1, result.rawRetrievedCount());
        assertEquals(0, result.selectedChunkCount());

        assertTrue(result.rejected());

        assertTrue(
                result.expectedRelevantSections().isEmpty()
        );

        assertTrue(
                result.expectedPrimarySections().isEmpty()
        );

        assertQualityMetricsNotApplicable(result);

        assertEquals(
                RejectionOutcome.CORRECT_REJECTION,
                result.rejectionOutcome()
        );
    }


    @Test
    void shouldDetectFalseAcceptanceOfUnanswerableQuestion() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.UNANSWERABLE,
                List.of()
        );

        mockSearch(List.of(
                createChunk(
                        UUID.randomUUID(), PAYMENTS,
                        "Diagnosis", 3, 0.30
                )
        ));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(1, result.rawRetrievedCount());
        assertEquals(1, result.selectedChunkCount());

        assertFalse(result.rejected());

        assertQualityMetricsNotApplicable(result);

        assertEquals(
                RejectionOutcome.FALSE_ACCEPTANCE,
                result.rejectionOutcome()
        );
    }


    @Test
    void shouldPreserveEvaluationMetadata() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.ANSWERABLE,
                List.of(paymentsDocument())
        );

        SemanticSearchResponse chunk = createChunk(
                UUID.randomUUID(),
                PAYMENTS,
                "Diagnosis",
                3,
                0.20
        );

        mockSearch(List.of(chunk));

        RetrievalEvaluationResult result =
                evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                );

        assertEquals(testCase.id(), result.caseId());
        assertEquals(testCase.split(), result.split());
        assertEquals(testCase.category(), result.category());
        assertEquals(testCase.question(), result.question());

        assertEquals(
                testCase.answerability(),
                result.answerability()
        );

        assertEquals(
                "SEMANTIC_BASELINE",
                result.retrievalStrategy()
        );

        assertEquals(TOP_K, result.topK());

        assertEquals(
                MAX_DISTANCE, result.maxDistance(), DELTA
        );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis"),
                        new DocumentSectionKey(PAYMENTS, "Symptoms"),
                        new DocumentSectionKey(PAYMENTS, "Likely causes")
                ),
                result.expectedRelevantSections()
        );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis")
                ),
                result.expectedPrimarySections()
        );

        assertEquals(
                List.of(chunk),
                result.rawRetrievedChunks()
        );

        assertEquals(
                List.of(chunk),
                result.selectedChunks()
        );

        verify(semanticSearchService, times(1))
                .search(QUESTION, TOP_K);

        verifyNoMoreInteractions(semanticSearchService);
    }


    @Test
    void shouldPropagateSearchExecutionFailure() {

        GoldenEvaluationCase testCase = createCase(
                Answerability.UNANSWERABLE,
                List.of()
        );

        IllegalStateException searchFailure =
                new IllegalStateException(
                        "Database connection failed"
                );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenThrow(searchFailure);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> evaluator.evaluate(
                        testCase, TOP_K, MAX_DISTANCE
                )
        );

        assertSame(searchFailure, exception);

        verify(semanticSearchService, times(1))
                .search(QUESTION, TOP_K);
    }

}
