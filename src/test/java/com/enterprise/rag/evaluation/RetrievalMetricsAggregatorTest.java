
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class RetrievalMetricsAggregatorTest {

    private static final int TOP_K = 3;

    private static final double MAX_DISTANCE = 0.40;

    private static final double DELTA = 0.0001;

    private static final String STRATEGY =
            "SEMANTIC_BASELINE";

    private static final String PAYMENTS =
            "01-payments-high-latency.md";


    private List<SemanticSearchResponse> createChunks(
            int count
    ) {

        UUID documentId = UUID.randomUUID();

        return IntStream.range(0, count)
                .mapToObj(index ->
                        new SemanticSearchResponse(
                                UUID.randomUUID(),
                                documentId,
                                index,
                                "Sample content",
                                0.20,
                                PAYMENTS,
                                "Payments High Latency",
                                "Diagnosis"
                        )
                )
                .toList();
    }

    private RetrievalEvaluationResult createResult(
            String caseId,
            Answerability answerability,
            int rawCount,
            int selectedCount,
            double precision,
            double recall,
            double reciprocalRank,
            double primaryAccuracy,
            double documentCoverage,
            double primaryCoverage,
            double documentContamination,
            double sectionContamination
    ) {

        List<SemanticSearchResponse> rawChunks =
                createChunks(rawCount);

        List<SemanticSearchResponse> selectedChunks =
                rawChunks.stream()
                        .limit(selectedCount)
                        .toList();

        List<DocumentSectionKey> expectedSections =
                answerability == Answerability.UNANSWERABLE
                        ? List.of()
                        : List.of(
                        new DocumentSectionKey(
                                PAYMENTS,
                                "Diagnosis"
                        )
                );

        return new RetrievalEvaluationResult(
                caseId,
                EvaluationSplit.DEVELOPMENT,
                "diagnosis",
                "Sample evaluation question",
                answerability,

                STRATEGY,
                TOP_K,
                MAX_DISTANCE,

                expectedSections,
                expectedSections,

                rawChunks,
                selectedChunks,

                precision,
                recall,
                reciprocalRank,
                primaryAccuracy,

                documentCoverage,
                primaryCoverage,

                documentContamination,
                sectionContamination,
                documentContamination > 0.0,

                RetrievalMetrics.classifyRejection(
                        answerability,
                        selectedChunks
                )
        );
    }

    private RetrievalEvaluationResult perfectResult(
            String caseId
    ) {

        return createResult(
                caseId,
                Answerability.ANSWERABLE,
                3, 3,
                1.0, 1.0,
                1.0, 1.0,
                1.0, 1.0,
                0.0, 0.0
        );
    }

    private RetrievalEvaluationResult falseRejectedResult(
            String caseId
    ) {

        return createResult(
                caseId,
                Answerability.ANSWERABLE,
                3, 0,
                0.0, 0.0,
                0.0, 0.0,
                0.0, 0.0,
                0.0, 0.0
        );
    }

    private RetrievalEvaluationResult unanswerableResult(
            String caseId,
            int selectedCount
    ) {

        return createResult(
                caseId,
                Answerability.UNANSWERABLE,
                3, selectedCount,
                Double.NaN, Double.NaN,
                Double.NaN, Double.NaN,
                Double.NaN, Double.NaN,
                Double.NaN, Double.NaN
        );
    }


    @Test
    void shouldCalculateMacroAverageQualityMetrics() {

        RetrievalEvaluationResult first =
                perfectResult("q1");

        RetrievalEvaluationResult second =
                createResult(
                        "q2",
                        Answerability.ANSWERABLE,
                        3, 3,
                        2.0 / 3, 0.50,
                        0.50, 0.0,
                        1.0, 0.50,
                        1.0 / 3, 1.0 / 3
                );

        RetrievalEvaluationResult third =
                createResult(
                        "q3",
                        Answerability.PARTIALLY_ANSWERABLE,
                        3, 1,
                        1.0 / 3, 0.50,
                        1.0, 1.0,
                        1.0, 1.0,
                        0.0, 0.0
                );

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(first, second, third)
                );

        assertEquals(
                2.0 / 3, summary.meanPrecisionAtK(), DELTA
        );

        assertEquals(
                2.0 / 3, summary.meanRecallAtK(), DELTA
        );

        assertEquals(
                2.5 / 3, summary.meanReciprocalRankAtK(), DELTA
        );

        assertEquals(
                2.0 / 3, summary.primarySectionAccuracyAt1(), DELTA
        );

        assertEquals(
                1.0, summary.meanDocumentCoverageAtK(), DELTA
        );

        assertEquals(
                2.5 / 3,
                summary.meanPrimarySectionCoverageAtK(),
                DELTA
        );

        assertEquals(
                1.0 / 9,
                summary.meanDocumentContaminationRatioAtK(),
                DELTA
        );

        assertEquals(
                1.0 / 9,
                summary.meanSectionContaminationRatioAtK(),
                DELTA
        );

        assertEquals(3, summary.totalQuestions());
        assertEquals(2, summary.answerableQuestions());
        assertEquals(1, summary.partiallyAnswerableQuestions());
        assertEquals(0, summary.unanswerableQuestions());
        assertEquals(3, summary.qualityApplicableQuestions());
    }

    @Test
    void shouldExcludeUnanswerableQuestionsFromQualityAverages() {

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(
                                perfectResult("q1"),
                                unanswerableResult("q2", 0),
                                unanswerableResult("q3", 1)
                        )
                );

        assertEquals(3, summary.totalQuestions());
        assertEquals(1, summary.qualityApplicableQuestions());
        assertEquals(2, summary.unanswerableQuestions());

        assertEquals(
                1.0, summary.meanPrecisionAtK(), DELTA
        );

        assertEquals(
                1.0, summary.meanRecallAtK(), DELTA
        );

        assertEquals(
                1.0, summary.meanReciprocalRankAtK(), DELTA
        );

        assertEquals(
                0.0, summary.documentContaminationRate(), DELTA
        );

        assertEquals(1, summary.correctRejectionCount());
        assertEquals(1, summary.falseAcceptanceCount());
    }


    @Test
    void shouldIncludeFalseRejectedQuestionsInQualityAverages() {

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(
                                perfectResult("q1"),
                                falseRejectedResult("q2")
                        )
                );

        assertEquals(2, summary.qualityApplicableQuestions());

        assertEquals(
                0.50, summary.meanPrecisionAtK(), DELTA
        );

        assertEquals(
                0.50, summary.meanRecallAtK(), DELTA
        );

        assertEquals(
                0.50, summary.meanReciprocalRankAtK(), DELTA
        );

        assertEquals(
                0.50, summary.meanDocumentCoverageAtK(), DELTA
        );

        assertEquals(
                0.50, summary.falseRejectionRate(), DELTA
        );
    }


    @Test
    void shouldAggregateRetrievalCounts() {

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(
                                perfectResult("q1"),
                                falseRejectedResult("q2"),
                                unanswerableResult("q3", 1)
                        )
                );

        assertEquals(9, summary.totalRawRetrievedChunks());
        assertEquals(4, summary.totalSelectedChunks());
        assertEquals(5, summary.totalFilteredChunks());

        assertEquals(
                3.0, summary.meanRawRetrievedChunks(), DELTA
        );

        assertEquals(
                4.0 / 3, summary.meanSelectedChunks(), DELTA
        );
    }


    @Test
    void shouldAggregateContaminationMetrics() {

        RetrievalEvaluationResult contaminated =
                createResult(
                        "q2",
                        Answerability.ANSWERABLE,
                        3, 3,
                        2.0 / 3, 0.50,
                        1.0, 1.0,
                        1.0, 1.0,
                        1.0 / 3, 2.0 / 3
                );

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(
                                perfectResult("q1"),
                                contaminated,
                                unanswerableResult("q3", 1)
                        )
                );

        assertEquals(1, summary.documentContaminatedQuestions());

        assertEquals(
                0.50, summary.documentContaminationRate(), DELTA
        );

        assertEquals(
                1.0 / 6,
                summary.meanDocumentContaminationRatioAtK(),
                DELTA
        );

        assertEquals(
                1.0 / 3,
                summary.meanSectionContaminationRatioAtK(),
                DELTA
        );
    }


    @Test
    void shouldAggregateRejectionCountsAndRates() {

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(
                                perfectResult("q1"),
                                perfectResult("q2"),
                                perfectResult("q3"),
                                falseRejectedResult("q4"),
                                unanswerableResult("q5", 0),
                                unanswerableResult("q6", 0),
                                unanswerableResult("q7", 1)
                        )
                );

        assertEquals(7, summary.totalQuestions());

        assertEquals(3, summary.correctAcceptanceCount());
        assertEquals(1, summary.falseRejectionCount());
        assertEquals(2, summary.correctRejectionCount());
        assertEquals(1, summary.falseAcceptanceCount());

        assertEquals(
                0.75, summary.correctAcceptanceRate(), DELTA
        );

        assertEquals(
                0.25, summary.falseRejectionRate(), DELTA
        );

        assertEquals(
                2.0 / 3, summary.correctRejectionRate(), DELTA
        );

        assertEquals(
                1.0 / 3, summary.falseAcceptanceRate(), DELTA
        );

        assertEquals(4, summary.expectedAcceptanceQuestions());
        assertEquals(3, summary.expectedRejectionQuestions());

        assertEquals(4, summary.acceptedQuestions());
        assertEquals(3, summary.rejectedQuestions());

        assertEquals(
                5.0 / 7,
                summary.rejectionDecisionAccuracy(),
                DELTA
        );
    }


    @Test
    void shouldHandleOnlyUnanswerableQuestions() {

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(
                                unanswerableResult("q1", 0),
                                unanswerableResult("q2", 1)
                        )
                );

        assertEquals(0, summary.qualityApplicableQuestions());

        assertTrue(Double.isNaN(summary.meanPrecisionAtK()));
        assertTrue(Double.isNaN(summary.meanRecallAtK()));
        assertTrue(Double.isNaN(summary.meanReciprocalRankAtK()));
        assertTrue(Double.isNaN(summary.primarySectionAccuracyAt1()));

        assertTrue(Double.isNaN(
                summary.meanDocumentCoverageAtK()
        ));

        assertTrue(Double.isNaN(
                summary.meanPrimarySectionCoverageAtK()
        ));

        assertTrue(Double.isNaN(
                summary.meanDocumentContaminationRatioAtK()
        ));

        assertTrue(Double.isNaN(
                summary.meanSectionContaminationRatioAtK()
        ));

        assertTrue(Double.isNaN(
                summary.documentContaminationRate()
        ));

        assertTrue(Double.isNaN(summary.correctAcceptanceRate()));
        assertTrue(Double.isNaN(summary.falseRejectionRate()));

        assertEquals(
                0.50, summary.correctRejectionRate(), DELTA
        );

        assertEquals(
                0.50, summary.falseAcceptanceRate(), DELTA
        );
    }


    @Test
    void shouldHandleOnlyAnswerableQuestions() {

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(
                                perfectResult("q1"),
                                falseRejectedResult("q2")
                        )
                );

        assertEquals(0, summary.unanswerableQuestions());

        assertTrue(Double.isNaN(summary.correctRejectionRate()));
        assertTrue(Double.isNaN(summary.falseAcceptanceRate()));

        assertEquals(
                0.50, summary.correctAcceptanceRate(), DELTA
        );

        assertEquals(
                0.50, summary.falseRejectionRate(), DELTA
        );

        assertEquals(
                0.50, summary.rejectionDecisionAccuracy(), DELTA
        );
    }


    @Test
    void shouldPreserveEvaluationConfiguration() {

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        List.of(perfectResult("q1"))
                );

        assertEquals(
                EvaluationSplit.DEVELOPMENT,
                summary.split()
        );

        assertEquals(STRATEGY, summary.retrievalStrategy());
        assertEquals(TOP_K, summary.topK());

        assertEquals(
                MAX_DISTANCE, summary.maxDistance(), DELTA
        );
    }


    @Test
    void shouldRejectNullOrEmptyResults() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(null)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of()
                )
        );
    }

    @Test
    void shouldRejectNullResultElements() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        Arrays.asList(
                                perfectResult("q1"),
                                null
                        )
                )
        );
    }

    @Test
    void shouldRejectDuplicateCaseIds() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(
                                perfectResult("q1"),
                                perfectResult("q1")
                        )
                )
        );
    }

    private RetrievalEvaluationResult withConfiguration(
            RetrievalEvaluationResult original,
            EvaluationSplit split,
            String strategy,
            int topK,
            double maxDistance
    ) {

        return new RetrievalEvaluationResult(
                original.caseId(),
                split,
                original.category(),
                original.question(),
                original.answerability(),

                strategy,
                topK,
                maxDistance,

                original.expectedRelevantSections(),
                original.expectedPrimarySections(),

                original.rawRetrievedChunks(),
                original.selectedChunks(),

                original.precisionAtK(),
                original.recallAtK(),
                original.reciprocalRankAtK(),
                original.primarySectionAccuracyAt1(),

                original.documentCoverageAtK(),
                original.primarySectionCoverageAtK(),

                original.documentContaminationRatioAtK(),
                original.sectionContaminationRatioAtK(),
                original.documentContaminated(),

                original.rejectionOutcome()
        );
    }


    @Test
    void shouldRejectMixedEvaluationSplits() {

        RetrievalEvaluationResult second =
                withConfiguration(
                        perfectResult("q2"),
                        EvaluationSplit.REGRESSION,
                        STRATEGY,
                        TOP_K,
                        MAX_DISTANCE
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(perfectResult("q1"), second)
                )
        );
    }

    @Test
    void shouldRejectMixedRetrievalStrategies() {

        RetrievalEvaluationResult second =
                withConfiguration(
                        perfectResult("q2"),
                        EvaluationSplit.DEVELOPMENT,
                        "COMBINED_RERANKING",
                        TOP_K,
                        MAX_DISTANCE
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(perfectResult("q1"), second)
                )
        );
    }

    @Test
    void shouldRejectMixedTopKConfigurations() {

        RetrievalEvaluationResult second =
                withConfiguration(
                        perfectResult("q2"),
                        EvaluationSplit.DEVELOPMENT,
                        STRATEGY,
                        5,
                        MAX_DISTANCE
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(perfectResult("q1"), second)
                )
        );
    }

    @Test
    void shouldRejectMixedDistanceThresholds() {

        RetrievalEvaluationResult second =
                withConfiguration(
                        perfectResult("q2"),
                        EvaluationSplit.DEVELOPMENT,
                        STRATEGY,
                        TOP_K,
                        0.50
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(perfectResult("q1"), second)
                )
        );
    }


    @Test
    void shouldRejectInvalidQualityMetrics() {

        double[] invalidValues = {
                -0.10,
                1.10,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY
        };

        for (double invalidValue : invalidValues) {

            RetrievalEvaluationResult invalid =
                    createResult(
                            "q1",
                            Answerability.ANSWERABLE,
                            3, 3,
                            invalidValue, 1.0,
                            1.0, 1.0,
                            1.0, 1.0,
                            0.0, 0.0
                    );

            assertThrows(
                    IllegalArgumentException.class,
                    () -> RetrievalMetricsAggregator.aggregate(
                            List.of(invalid)
                    )
            );
        }
    }


    private RetrievalEvaluationResult withIntegrityFields(
            RetrievalEvaluationResult original,
            boolean documentContaminated,
            RejectionOutcome rejectionOutcome
    ) {

        return new RetrievalEvaluationResult(
                original.caseId(),
                original.split(),
                original.category(),
                original.question(),
                original.answerability(),

                original.retrievalStrategy(),
                original.topK(),
                original.maxDistance(),

                original.expectedRelevantSections(),
                original.expectedPrimarySections(),

                original.rawRetrievedChunks(),
                original.selectedChunks(),

                original.precisionAtK(),
                original.recallAtK(),
                original.reciprocalRankAtK(),
                original.primarySectionAccuracyAt1(),

                original.documentCoverageAtK(),
                original.primarySectionCoverageAtK(),

                original.documentContaminationRatioAtK(),
                original.sectionContaminationRatioAtK(),
                documentContaminated,

                rejectionOutcome
        );
    }


    @Test
    void shouldRejectInconsistentRejectionOutcome() {

        RetrievalEvaluationResult invalid =
                withIntegrityFields(
                        perfectResult("q1"),
                        false,
                        RejectionOutcome.FALSE_REJECTION
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(invalid)
                )
        );
    }


    @Test
    void shouldRejectInconsistentContaminationFlag() {

        RetrievalEvaluationResult invalid =
                withIntegrityFields(
                        perfectResult("q1"),
                        true,
                        RejectionOutcome.CORRECT_ACCEPTANCE
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(invalid)
                )
        );
    }


    @Test
    void shouldRejectQualityMetricsForUnanswerableQuestion() {

        RetrievalEvaluationResult invalid =
                createResult(
                        "q1",
                        Answerability.UNANSWERABLE,
                        3, 0,
                        0.0, 0.0,
                        0.0, 0.0,
                        0.0, 0.0,
                        0.0, 0.0
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetricsAggregator.aggregate(
                        List.of(invalid)
                )
        );
    }


}
