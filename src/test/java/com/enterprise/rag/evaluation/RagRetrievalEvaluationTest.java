package com.enterprise.rag.evaluation;

import com.enterprise.rag.service.SemanticSearchService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.junit.jupiter.api.Tag("benchmark")
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="rag.benchmark", matches="true")
class RagRetrievalEvaluationTest {

    private static final int TOP_K = 3;

    private static final double MAX_DISTANCE = 0.40;

    private static final String RETRIEVAL_STRATEGY =
            "SEMANTIC_BASELINE";

    private static final int REGRESSION_QUESTION_COUNT = 10;

    private static final int DEVELOPMENT_QUESTION_COUNT = 22;

    @Autowired
    private SemanticSearchService semanticSearchService;

    private RetrievalBenchmarkRunner benchmarkRunner;

    @BeforeEach
    void setUp() {

        GoldenDatasetLoader datasetLoader =
                new GoldenDatasetLoader();

        BaselineRetrievalSelector retrievalSelector =
                new BaselineRetrievalSelector(
                        semanticSearchService
                );

        RetrievalEvaluator retrievalEvaluator =
                new RetrievalEvaluator(
                        retrievalSelector
                );

        benchmarkRunner =
                new RetrievalBenchmarkRunner(
                        datasetLoader,
                        retrievalEvaluator
                );
    }

    @Test
    void shouldLoadSemanticSearchService() {

        assertNotNull(semanticSearchService);

        assertNotNull(benchmarkRunner);

        System.out.println(
                "Retrieval evaluation framework "
                        + "initialized successfully"
        );
    }

    @Test
    void shouldExecuteRegressionBaseline() {

        RetrievalBenchmarkResult result =
                benchmarkRunner.run(
                        EvaluationSplit.REGRESSION,
                        TOP_K,
                        MAX_DISTANCE
                );

        validateBenchmarkResult(
                result,
                EvaluationSplit.REGRESSION,
                REGRESSION_QUESTION_COUNT
        );

        System.out.println(
                "Regression baseline completed successfully"
        );

        System.out.println(
                RetrievalBenchmarkReporter.generateReport(result)
        );
    }

    @Test
    void shouldExecuteDevelopmentBaseline() {

        RetrievalBenchmarkResult result =
                benchmarkRunner.run(
                        EvaluationSplit.DEVELOPMENT,
                        TOP_K,
                        MAX_DISTANCE
                );

        validateBenchmarkResult(
                result,
                EvaluationSplit.DEVELOPMENT,
                DEVELOPMENT_QUESTION_COUNT
        );

        System.out.println(
                "Development baseline completed successfully"
        );

        System.out.println(
                RetrievalBenchmarkReporter.generateReport(result)
        );
    }

    private void validateBenchmarkResult(
            RetrievalBenchmarkResult result,
            EvaluationSplit expectedSplit,
            int expectedQuestionCount
    ) {

        assertNotNull(result);

        RetrievalEvaluationSummary summary =
                result.summary();

        assertNotNull(summary);

        // Validate benchmark configuration

        assertEquals(
                expectedSplit,
                summary.split()
        );

        assertEquals(
                RETRIEVAL_STRATEGY,
                summary.retrievalStrategy()
        );

        assertEquals(
                TOP_K,
                summary.topK()
        );

        assertEquals(
                MAX_DISTANCE,
                summary.maxDistance(),
                0.000001
        );

        // Validate question counts

        assertEquals(
                expectedQuestionCount,
                result.totalQuestions()
        );

        assertEquals(
                expectedQuestionCount,
                summary.totalQuestions()
        );

        assertEquals(
                expectedQuestionCount,
                summary.answerableQuestions()
                        + summary.partiallyAnswerableQuestions()
                        + summary.unanswerableQuestions()
        );

        assertEquals(
                summary.answerableQuestions()
                        + summary.partiallyAnswerableQuestions(),
                summary.qualityApplicableQuestions()
        );

        // Validate retrieval counts

        assertTrue(
                summary.totalRawRetrievedChunks()
                        <= expectedQuestionCount * TOP_K
        );

        assertTrue(
                summary.totalSelectedChunks()
                        <= summary.totalRawRetrievedChunks()
        );

        assertTrue(
                summary.totalFilteredChunks() >= 0
        );

        // Validate rejection outcome distribution

        assertEquals(
                expectedQuestionCount,
                summary.correctAcceptanceCount()
                        + summary.falseAcceptanceCount()
                        + summary.correctRejectionCount()
                        + summary.falseRejectionCount()
        );

        assertEquals(
                summary.expectedAcceptanceQuestions(),
                summary.correctAcceptanceCount()
                        + summary.falseRejectionCount()
        );

        assertEquals(
                summary.expectedRejectionQuestions(),
                summary.correctRejectionCount()
                        + summary.falseAcceptanceCount()
        );

        // Validate diagnostic result counts

        assertEquals(
                summary.falseRejectionCount(),
                result.falseRejections().size()
        );

        assertEquals(
                summary.falseAcceptanceCount(),
                result.falseAcceptances().size()
        );

        assertEquals(
                summary.documentContaminatedQuestions(),
                result.contaminatedQuestions().size()
        );

        // Validate individual evaluation results

        for (RetrievalEvaluationResult questionResult
                : result.questionResults()) {

            assertEquals(
                    expectedSplit,
                    questionResult.split()
            );

            assertTrue(
                    questionResult.rawRetrievedCount()
                            <= TOP_K
            );

            assertTrue(
                    questionResult.selectedChunkCount()
                            <= questionResult.rawRetrievedCount()
            );

            assertTrue(
                    questionResult.selectedChunks()
                            .stream()
                            .allMatch(chunk ->
                                    chunk.distance()
                                            <= MAX_DISTANCE
                            )
            );
        }
    }
}
