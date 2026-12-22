package com.enterprise.rag.evaluation;

import java.util.List;
import java.util.function.Supplier;
import com.enterprise.rag.retrieval.*;
import java.util.Objects;

public final class RetrievalEvaluator {

    private static final String RETRIEVAL_STRATEGY =
            "SEMANTIC_BASELINE";

    private final BaselineRetrievalSelector retrievalSelector;

    public RetrievalEvaluator(
            BaselineRetrievalSelector retrievalSelector
    ) {
        this.retrievalSelector =
                Objects.requireNonNull(retrievalSelector);
    }

    public RetrievalEvaluationResult evaluate(
            GoldenEvaluationCase testCase,
            int topK,
            double maxDistance
    ) {

        return evaluateSelection(testCase, topK, maxDistance, RETRIEVAL_STRATEGY,
                () -> retrievalSelector.select(testCase.question(), topK, maxDistance));
    }

    public RetrievalEvaluationResult evaluate(GoldenEvaluationCase testCase,
                                              CandidatePool pool, RetrievalOutcome outcome) {
        RetrievalConfig config = outcome.config();
        return evaluateSelection(testCase, config.finalK(), config.maxDistance(),
                config.strategy().name(), () -> new RetrievalSelection(
                        pool.rawRetrievedChunks(), outcome.selectedChunks().stream()
                        .map(RankedChunk::chunk).toList()));
    }

    private RetrievalEvaluationResult evaluateSelection(GoldenEvaluationCase testCase,
                                                        int topK, double maxDistance, String strategy,
                                                        Supplier<RetrievalSelection> selectionSupplier) {
        Objects.requireNonNull(testCase, "Evaluation case must not be null");

        Answerability answerability = Objects.requireNonNull(
                testCase.answerability(),
                "Answerability must not be null"
        );

        // Step 1: Map expected relevant sections
        List<DocumentSectionKey> expectedRelevantSections =
                EvaluationSectionMapper.toExpectedRelevantSections(
                        testCase.expectedDocuments()
                );

        // Step 2: Map expected primary sections
        List<DocumentSectionKey> expectedPrimarySections =
                EvaluationSectionMapper.toExpectedPrimarySections(
                        testCase.expectedDocuments()
                );

        // Step 3: Execute baseline retrieval
        RetrievalSelection selection = selectionSupplier.get();

        // Step 4: Map actual selected chunks
        List<DocumentSectionKey> retrievedSections =
                EvaluationSectionMapper.toRetrievedSections(
                        selection.selectedChunks()
                );

        // Step 5: Classify retrieval rejection
        RejectionOutcome rejectionOutcome =
                RetrievalMetrics.classifyRejection(
                        answerability,
                        selection.selectedChunks()
                );

        // Step 6: Determine metric applicability
        boolean qualityApplicable =
                answerability == Answerability.ANSWERABLE
                        || answerability == Answerability.PARTIALLY_ANSWERABLE;

        double precision = Double.NaN;
        double recall = Double.NaN;
        double reciprocalRank = Double.NaN;
        double primarySectionAccuracy = Double.NaN;
        double documentCoverage = Double.NaN;
        double primarySectionCoverage = Double.NaN;
        double documentContaminationRatio = Double.NaN;
        double sectionContaminationRatio = Double.NaN;

        boolean documentContaminated = false;

        // Step 7: Calculate retrieval quality metrics
        if (qualityApplicable) {

            precision = RetrievalMetrics.precisionAtK(
                    retrievedSections,
                    expectedRelevantSections,
                    topK
            );

            recall = RetrievalMetrics.recallAtK(
                    retrievedSections,
                    expectedRelevantSections,
                    topK
            );

            reciprocalRank = RetrievalMetrics.reciprocalRankAtK(
                    retrievedSections,
                    expectedPrimarySections,
                    topK
            );

            primarySectionAccuracy =
                    RetrievalMetrics.primarySectionAccuracyAt1(
                            retrievedSections,
                            expectedPrimarySections
                    );

            documentCoverage =
                    RetrievalMetrics.documentCoverageAtK(
                            retrievedSections,
                            expectedRelevantSections,
                            topK
                    );

            primarySectionCoverage =
                    RetrievalMetrics.primarySectionCoverageAtK(
                            retrievedSections,
                            expectedPrimarySections,
                            topK
                    );

            documentContaminationRatio =
                    RetrievalMetrics.documentContaminationRatioAtK(
                            retrievedSections,
                            expectedRelevantSections,
                            topK
                    );

            sectionContaminationRatio =
                    RetrievalMetrics.sectionContaminationRatioAtK(
                            retrievedSections,
                            expectedRelevantSections,
                            topK
                    );

            documentContaminated =
                    RetrievalMetrics.hasDocumentContaminationAtK(
                            retrievedSections,
                            expectedRelevantSections,
                            topK
                    );
        }

        // Step 8: Construct complete evaluation result
        return new RetrievalEvaluationResult(
                testCase.id(),
                testCase.split(),
                testCase.category(),
                testCase.question(),
                answerability,

                strategy,
                topK,
                maxDistance,

                expectedRelevantSections,
                expectedPrimarySections,

                selection.rawRetrievedChunks(),
                selection.selectedChunks(),

                precision,
                recall,

                reciprocalRank,
                primarySectionAccuracy,

                documentCoverage,
                primarySectionCoverage,

                documentContaminationRatio,
                sectionContaminationRatio,
                documentContaminated,

                rejectionOutcome
        );
    }
}
