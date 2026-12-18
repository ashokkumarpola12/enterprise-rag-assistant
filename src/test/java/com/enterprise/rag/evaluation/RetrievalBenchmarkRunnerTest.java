
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.service.SemanticSearchService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RetrievalBenchmarkRunnerTest {

    private static final int TOP_K = 3;

    private static final double MAX_DISTANCE = 0.40;

    private static final double DELTA = 0.0001;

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
            EvaluationSplit split,
            String question,
            Answerability answerability,
            List<ExpectedDocument> expectedDocuments
    ) {

        return new GoldenEvaluationCase(
                caseId,
                split,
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

    private GoldenEvaluationCase answerableCase(
            String caseId,
            EvaluationSplit split,
            String question
    ) {

        return createCase(
                caseId,
                split,
                question,
                Answerability.ANSWERABLE,
                List.of(
                        new ExpectedDocument(
                                PAYMENTS,
                                "Diagnosis",
                                List.of("Diagnosis")
                        )
                )
        );
    }

    private GoldenEvaluationCase unanswerableCase(
            String caseId,
            EvaluationSplit split,
            String question
    ) {

        return createCase(
                caseId,
                split,
                question,
                Answerability.UNANSWERABLE,
                List.of()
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

    private void mockDataset(
            EvaluationSplit split,
            List<GoldenEvaluationCase> cases
    ) {

        when(datasetLoader.loadBySplit(split))
                .thenReturn(cases);
    }

    private void mockSearch(
            String question,
            List<SemanticSearchResponse> chunks
    ) {

        when(semanticSearchService.search(question, TOP_K))
                .thenReturn(chunks);
    }


    @Test
    void shouldExecuteRegressionBenchmark() {

        GoldenEvaluationCase first = answerableCase(
                "reg-01",
                EvaluationSplit.REGRESSION,
                "How do I diagnose payments latency?"
        );

        GoldenEvaluationCase second = unanswerableCase(
                "reg-02",
                EvaluationSplit.REGRESSION,
                "What is the travel reimbursement policy?"
        );

        mockDataset(
                EvaluationSplit.REGRESSION,
                List.of(first, second)
        );

        mockSearch(
                first.question(),
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        )
                )
        );

        mockSearch(second.question(), List.of());

        RetrievalBenchmarkResult result = runner.run(
                EvaluationSplit.REGRESSION,
                TOP_K,
                MAX_DISTANCE
        );

        assertEquals(2, result.totalQuestions());

        assertEquals(
                EvaluationSplit.REGRESSION,
                result.summary().split()
        );

        assertEquals(1, result.summary().answerableQuestions());
        assertEquals(1, result.summary().unanswerableQuestions());

        assertEquals(
                1.0 / 3,
                result.summary().meanPrecisionAtK(),
                DELTA
        );

        assertEquals(
                1.0,
                result.summary().meanRecallAtK(),
                DELTA
        );

        assertEquals(
                1.0,
                result.summary().correctAcceptanceRate(),
                DELTA
        );

        assertEquals(
                1.0,
                result.summary().correctRejectionRate(),
                DELTA
        );

        verify(datasetLoader, times(1))
                .loadBySplit(EvaluationSplit.REGRESSION);

        verify(semanticSearchService, times(1))
                .search(first.question(), TOP_K);

        verify(semanticSearchService, times(1))
                .search(second.question(), TOP_K);

        verifyNoMoreInteractions(
                datasetLoader,
                semanticSearchService
        );
    }

    @Test
    void shouldExecuteDevelopmentBenchmark() {

        GoldenEvaluationCase testCase = createCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "How do I diagnose payments latency "
                        + "and who is the on-call engineer?",
                Answerability.PARTIALLY_ANSWERABLE,
                List.of(
                        new ExpectedDocument(
                                PAYMENTS,
                                "Diagnosis",
                                List.of("Diagnosis")
                        )
                )
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(testCase)
        );

        mockSearch(
                testCase.question(),
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.25
                        )
                )
        );

        RetrievalBenchmarkResult result = runner.run(
                EvaluationSplit.DEVELOPMENT,
                TOP_K,
                MAX_DISTANCE
        );

        assertEquals(1, result.totalQuestions());

        assertEquals(
                EvaluationSplit.DEVELOPMENT,
                result.summary().split()
        );

        assertEquals(
                1,
                result.summary().partiallyAnswerableQuestions()
        );

        assertEquals(
                1,
                result.summary().qualityApplicableQuestions()
        );

        assertEquals(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                result.questionResults().getFirst()
                        .rejectionOutcome()
        );

        verify(datasetLoader)
                .loadBySplit(EvaluationSplit.DEVELOPMENT);

        verifyNoMoreInteractions(datasetLoader);
    }


    @Test
    void shouldPreserveQuestionExecutionOrder() {

        GoldenEvaluationCase first = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "First question"
        );

        GoldenEvaluationCase second = answerableCase(
                "dev-02",
                EvaluationSplit.DEVELOPMENT,
                "Second question"
        );

        GoldenEvaluationCase third = answerableCase(
                "dev-03",
                EvaluationSplit.DEVELOPMENT,
                "Third question"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(first, second, third)
        );

        mockSearch(first.question(), List.of());
        mockSearch(second.question(), List.of());
        mockSearch(third.question(), List.of());

        RetrievalBenchmarkResult result = runner.run(
                EvaluationSplit.DEVELOPMENT,
                TOP_K,
                MAX_DISTANCE
        );

        InOrder inOrder = inOrder(
                datasetLoader,
                semanticSearchService
        );

        inOrder.verify(datasetLoader)
                .loadBySplit(EvaluationSplit.DEVELOPMENT);

        inOrder.verify(semanticSearchService)
                .search(first.question(), TOP_K);

        inOrder.verify(semanticSearchService)
                .search(second.question(), TOP_K);

        inOrder.verify(semanticSearchService)
                .search(third.question(), TOP_K);

        inOrder.verifyNoMoreInteractions();

        assertEquals(
                List.of("dev-01", "dev-02", "dev-03"),
                result.questionResults().stream()
                        .map(RetrievalEvaluationResult::caseId)
                        .toList()
        );
    }


    @Test
    void shouldPropagateRetrievalConfiguration() {

        GoldenEvaluationCase testCase = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Payments diagnosis"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(testCase)
        );

        int customTopK = 5;

        double customDistance = 0.25;

        when(semanticSearchService.search(
                testCase.question(),
                customTopK
        )).thenReturn(
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        ),
                        createChunk(
                                AUTH,
                                "Diagnosis",
                                0.30
                        )
                )
        );

        RetrievalBenchmarkResult result = runner.run(
                EvaluationSplit.DEVELOPMENT,
                customTopK,
                customDistance
        );

        assertEquals(customTopK, result.summary().topK());

        assertEquals(
                customDistance,
                result.summary().maxDistance(),
                DELTA
        );

        assertEquals(
                2,
                result.summary().totalRawRetrievedChunks()
        );

        assertEquals(
                1,
                result.summary().totalSelectedChunks()
        );

        assertEquals(
                0.20,
                result.summary().meanPrecisionAtK(),
                DELTA
        );

        verify(semanticSearchService)
                .search(testCase.question(), customTopK);
    }


    @Test
    void shouldIdentifyProblematicQuestions() {

        GoldenEvaluationCase first = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Answerable but rejected"
        );

        GoldenEvaluationCase second = unanswerableCase(
                "dev-02",
                EvaluationSplit.DEVELOPMENT,
                "Unanswerable but accepted"
        );

        GoldenEvaluationCase third = answerableCase(
                "dev-03",
                EvaluationSplit.DEVELOPMENT,
                "Contaminated retrieval"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(first, second, third)
        );

        mockSearch(first.question(), List.of());

        mockSearch(
                second.question(),
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        )
                )
        );

        mockSearch(
                third.question(),
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        ),
                        createChunk(
                                AUTH,
                                "Diagnosis",
                                0.30
                        )
                )
        );

        RetrievalBenchmarkResult result = runner.run(
                EvaluationSplit.DEVELOPMENT,
                TOP_K,
                MAX_DISTANCE
        );

        assertEquals(
                List.of("dev-01"),
                result.falseRejections().stream()
                        .map(RetrievalEvaluationResult::caseId)
                        .toList()
        );

        assertEquals(
                List.of("dev-02"),
                result.falseAcceptances().stream()
                        .map(RetrievalEvaluationResult::caseId)
                        .toList()
        );

        assertEquals(
                List.of("dev-03"),
                result.contaminatedQuestions().stream()
                        .map(RetrievalEvaluationResult::caseId)
                        .toList()
        );

        assertEquals(1, result.summary().falseRejectionCount());
        assertEquals(1, result.summary().falseAcceptanceCount());

        assertEquals(
                1,
                result.summary().documentContaminatedQuestions()
        );
    }


    @Test
    void shouldProtectBenchmarkResultsFromModification() {

        GoldenEvaluationCase testCase = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Payments diagnosis"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(testCase)
        );

        mockSearch(testCase.question(), List.of());

        RetrievalBenchmarkResult result = runner.run(
                EvaluationSplit.DEVELOPMENT,
                TOP_K,
                MAX_DISTANCE
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.questionResults().clear()
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.falseRejections().clear()
        );

        assertEquals(1, result.totalQuestions());
        assertEquals(1, result.summary().totalQuestions());
    }


    @Test
    void shouldPreventHeldOutExecution() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> runner.run(
                        EvaluationSplit.HELD_OUT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        assertTrue(
                exception.getMessage().contains("Held-out")
        );

        verifyNoInteractions(
                datasetLoader,
                semanticSearchService
        );
    }


    @Test
    void shouldRejectNullEvaluationSplit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> runner.run(
                        null,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        verifyNoInteractions(
                datasetLoader,
                semanticSearchService
        );
    }

    @Test
    void shouldRejectInvalidTopK() {

        for (int invalidTopK : new int[]{0, -1}) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> runner.run(
                            EvaluationSplit.DEVELOPMENT,
                            invalidTopK,
                            MAX_DISTANCE
                    )
            );
        }

        verifyNoInteractions(
                datasetLoader,
                semanticSearchService
        );
    }

    @Test
    void shouldRejectInvalidDistanceThresholds() {

        double[] invalidDistances = {
                -0.10,
                2.10,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY
        };

        for (double invalidDistance : invalidDistances) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> runner.run(
                            EvaluationSplit.DEVELOPMENT,
                            TOP_K,
                            invalidDistance
                    )
            );
        }

        verifyNoInteractions(
                datasetLoader,
                semanticSearchService
        );
    }


    @Test
    void shouldRejectEmptyDataset() {

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of()
        );

        assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        verifyNoInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectNullDataset() {

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                null
        );

        assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        verifyNoInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectNullEvaluationCase() {

        GoldenEvaluationCase valid = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Valid question"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                Arrays.asList(valid, null)
        );

        assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        verifyNoInteractions(semanticSearchService);
    }


    @Test
    void shouldRejectUnexpectedDatasetSplit() {

        GoldenEvaluationCase first = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Development question"
        );

        GoldenEvaluationCase second = answerableCase(
                "reg-01",
                EvaluationSplit.REGRESSION,
                "Regression question"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(first, second)
        );

        assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        verifyNoInteractions(semanticSearchService);
    }


    @Test
    void shouldRejectDuplicateCaseIdsBeforeRetrieval() {

        GoldenEvaluationCase first = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "First question"
        );

        GoldenEvaluationCase second = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Second question"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(first, second)
        );

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        assertTrue(
                exception.getMessage().contains(
                        "Duplicate evaluation case ID"
                )
        );

        verifyNoInteractions(semanticSearchService);
    }


    @Test
    void shouldRejectInvalidCaseIds() {

        for (String invalidId : new String[]{null, "", " "}) {

            GoldenEvaluationCase invalid = answerableCase(
                    invalidId,
                    EvaluationSplit.DEVELOPMENT,
                    "Valid question"
            );

            mockDataset(
                    EvaluationSplit.DEVELOPMENT,
                    List.of(invalid)
            );

            assertThrows(
                    IllegalStateException.class,
                    () -> runner.run(
                            EvaluationSplit.DEVELOPMENT,
                            TOP_K,
                            MAX_DISTANCE
                    )
            );
        }

        verifyNoInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectInvalidQuestions() {

        for (String question : new String[]{null, "", " "}) {

            GoldenEvaluationCase invalid = answerableCase(
                    "dev-01",
                    EvaluationSplit.DEVELOPMENT,
                    question
            );

            mockDataset(
                    EvaluationSplit.DEVELOPMENT,
                    List.of(invalid)
            );

            assertThrows(
                    IllegalStateException.class,
                    () -> runner.run(
                            EvaluationSplit.DEVELOPMENT,
                            TOP_K,
                            MAX_DISTANCE
                    )
            );
        }

        verifyNoInteractions(semanticSearchService);
    }


    @Test
    void shouldRejectMissingAnswerability() {

        GoldenEvaluationCase invalid = createCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Sample question",
                null,
                List.of()
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(invalid)
        );

        assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        verifyNoInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectMissingExpectedDocuments() {

        GoldenEvaluationCase invalid = createCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "Sample question",
                Answerability.ANSWERABLE,
                null
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(invalid)
        );

        assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        verifyNoInteractions(semanticSearchService);
    }


    @Test
    void shouldStopBenchmarkWhenRetrievalFails() {

        GoldenEvaluationCase first = answerableCase(
                "dev-01",
                EvaluationSplit.DEVELOPMENT,
                "First question"
        );

        GoldenEvaluationCase second = answerableCase(
                "dev-02",
                EvaluationSplit.DEVELOPMENT,
                "Second question"
        );

        GoldenEvaluationCase third = answerableCase(
                "dev-03",
                EvaluationSplit.DEVELOPMENT,
                "Third question"
        );

        mockDataset(
                EvaluationSplit.DEVELOPMENT,
                List.of(first, second, third)
        );

        mockSearch(
                first.question(),
                List.of(
                        createChunk(
                                PAYMENTS,
                                "Diagnosis",
                                0.20
                        )
                )
        );

        IllegalStateException searchFailure =
                new IllegalStateException(
                        "Database connection failed"
                );

        when(semanticSearchService.search(
                second.question(),
                TOP_K
        )).thenThrow(searchFailure);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> runner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                )
        );

        assertSame(searchFailure, exception);

        verify(semanticSearchService, times(1))
                .search(first.question(), TOP_K);

        verify(semanticSearchService, times(1))
                .search(second.question(), TOP_K);

        verify(semanticSearchService, never())
                .search(third.question(), TOP_K);

        verifyNoMoreInteractions(semanticSearchService);
    }

}
