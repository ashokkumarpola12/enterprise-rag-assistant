
package com.enterprise.rag.evaluation;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.ToDoubleFunction;

public final class RetrievalMetricsAggregator {

    private RetrievalMetricsAggregator() {
    }

    public static RetrievalEvaluationSummary aggregate(
            List<RetrievalEvaluationResult> results
    ) {

        validateResults(results);

        RetrievalEvaluationResult first = results.getFirst();

        // Step 1: Dataset distribution

        int totalQuestions = results.size();

        int answerableQuestions = countByAnswerability(
                results,
                Answerability.ANSWERABLE
        );

        int partiallyAnswerableQuestions = countByAnswerability(
                results,
                Answerability.PARTIALLY_ANSWERABLE
        );

        int unanswerableQuestions = countByAnswerability(
                results,
                Answerability.UNANSWERABLE
        );

        // Step 2: Identify quality-applicable questions

        List<RetrievalEvaluationResult> qualityResults =
                results.stream()
                        .filter(
                                RetrievalEvaluationResult
                                        ::isRetrievalQualityApplicable
                        )
                        .toList();

        int qualityApplicableQuestions = qualityResults.size();

        // Step 3: Aggregate retrieval counts

        int totalRawRetrievedChunks =
                results.stream()
                        .mapToInt(
                                RetrievalEvaluationResult
                                        ::rawRetrievedCount
                        )
                        .sum();

        int totalSelectedChunks =
                results.stream()
                        .mapToInt(
                                RetrievalEvaluationResult
                                        ::selectedChunkCount
                        )
                        .sum();

        double meanRawRetrievedChunks =
                (double) totalRawRetrievedChunks / totalQuestions;

        double meanSelectedChunks =
                (double) totalSelectedChunks / totalQuestions;

        // Step 4: Aggregate relevance metrics

        double meanPrecisionAtK = mean(
                qualityResults,
                RetrievalEvaluationResult::precisionAtK
        );

        double meanRecallAtK = mean(
                qualityResults,
                RetrievalEvaluationResult::recallAtK
        );

        // Step 5: Aggregate ranking metrics

        double meanReciprocalRankAtK = mean(
                qualityResults,
                RetrievalEvaluationResult::reciprocalRankAtK
        );

        double primarySectionAccuracyAt1 = mean(
                qualityResults,
                RetrievalEvaluationResult::primarySectionAccuracyAt1
        );

        // Step 6: Aggregate coverage metrics

        double meanDocumentCoverageAtK = mean(
                qualityResults,
                RetrievalEvaluationResult::documentCoverageAtK
        );

        double meanPrimarySectionCoverageAtK = mean(
                qualityResults,
                RetrievalEvaluationResult::primarySectionCoverageAtK
        );

        // Step 7: Aggregate contamination metrics

        double meanDocumentContaminationRatioAtK = mean(
                qualityResults,
                RetrievalEvaluationResult
                        ::documentContaminationRatioAtK
        );

        double meanSectionContaminationRatioAtK = mean(
                qualityResults,
                RetrievalEvaluationResult
                        ::sectionContaminationRatioAtK
        );

        int documentContaminatedQuestions =
                (int) qualityResults.stream()
                        .filter(
                                RetrievalEvaluationResult
                                        ::documentContaminated
                        )
                        .count();

        double documentContaminationRate =
                qualityApplicableQuestions == 0
                        ? Double.NaN
                        : (double) documentContaminatedQuestions
                          / qualityApplicableQuestions;

        // Step 8: Collect rejection outcomes

        List<RejectionOutcome> rejectionOutcomes =
                results.stream()
                        .map(
                                RetrievalEvaluationResult
                                        ::rejectionOutcome
                        )
                        .toList();

        int correctAcceptanceCount = countOutcome(
                rejectionOutcomes,
                RejectionOutcome.CORRECT_ACCEPTANCE
        );

        int falseAcceptanceCount = countOutcome(
                rejectionOutcomes,
                RejectionOutcome.FALSE_ACCEPTANCE
        );

        int correctRejectionCount = countOutcome(
                rejectionOutcomes,
                RejectionOutcome.CORRECT_REJECTION
        );

        int falseRejectionCount = countOutcome(
                rejectionOutcomes,
                RejectionOutcome.FALSE_REJECTION
        );

        // Step 9: Calculate rejection rates

        double correctAcceptanceRate =
                RetrievalMetrics.correctAcceptanceRate(
                        rejectionOutcomes
                );

        double falseAcceptanceRate =
                RetrievalMetrics.falseAcceptanceRate(
                        rejectionOutcomes
                );

        double correctRejectionRate =
                RetrievalMetrics.correctRejectionRate(
                        rejectionOutcomes
                );

        double falseRejectionRate =
                RetrievalMetrics.falseRejectionRate(
                        rejectionOutcomes
                );

        // Step 10: Construct aggregate summary

        return new RetrievalEvaluationSummary(

                first.split(),
                first.retrievalStrategy(),
                first.topK(),
                first.maxDistance(),

                totalQuestions,
                answerableQuestions,
                partiallyAnswerableQuestions,
                unanswerableQuestions,
                qualityApplicableQuestions,

                totalRawRetrievedChunks,
                totalSelectedChunks,
                meanRawRetrievedChunks,
                meanSelectedChunks,

                meanPrecisionAtK,
                meanRecallAtK,

                meanReciprocalRankAtK,
                primarySectionAccuracyAt1,

                meanDocumentCoverageAtK,
                meanPrimarySectionCoverageAtK,

                meanDocumentContaminationRatioAtK,
                meanSectionContaminationRatioAtK,
                documentContaminatedQuestions,
                documentContaminationRate,

                correctAcceptanceCount,
                falseAcceptanceCount,
                correctRejectionCount,
                falseRejectionCount,

                correctAcceptanceRate,
                falseAcceptanceRate,
                correctRejectionRate,
                falseRejectionRate
        );
    }

    private static int countByAnswerability(
            List<RetrievalEvaluationResult> results,
            Answerability answerability
    ) {

        return (int) results.stream()
                .filter(result ->
                        result.answerability() == answerability
                )
                .count();
    }

    private static int countOutcome(
            List<RejectionOutcome> outcomes,
            RejectionOutcome expectedOutcome
    ) {

        return (int) outcomes.stream()
                .filter(outcome ->
                        outcome == expectedOutcome
                )
                .count();
    }

    private static double mean(
            List<RetrievalEvaluationResult> results,
            ToDoubleFunction<RetrievalEvaluationResult> metric
    ) {

        return results.stream()
                .mapToDouble(metric)
                .average()
                .orElse(Double.NaN);
    }


    private static void validateResults(
            List<RetrievalEvaluationResult> results
    ) {

        if (results == null || results.isEmpty()) {
            throw new IllegalArgumentException(
                    "Evaluation results must not be null or empty"
            );
        }

        if (results.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                    "Evaluation results must not contain null"
            );
        }

        RetrievalEvaluationResult first = results.getFirst();

        if (first.split() == null
                || first.retrievalStrategy() == null
                || first.retrievalStrategy().isBlank()
                || first.topK() <= 0
                || !Double.isFinite(first.maxDistance())
                || first.maxDistance() < 0.0
                || first.maxDistance() > 2.0) {

            throw new IllegalArgumentException(
                    "Invalid evaluation configuration"
            );
        }

        Set<String> caseIds = new HashSet<>();

        for (RetrievalEvaluationResult result : results) {

            // Validate case identity

            if (result.caseId() == null
                    || result.caseId().isBlank()) {

                throw new IllegalArgumentException(
                        "Evaluation case ID must not be null or blank"
                );
            }

            if (!caseIds.add(result.caseId())) {
                throw new IllegalArgumentException(
                        "Duplicate evaluation case ID: "
                                + result.caseId()
                );
            }

            // Validate dataset split

            if (result.split() != first.split()) {
                throw new IllegalArgumentException(
                        "Cannot aggregate different evaluation splits"
                );
            }

            // Validate retrieval strategy

            if (!Objects.equals(
                    result.retrievalStrategy(),
                    first.retrievalStrategy()
            )) {

                throw new IllegalArgumentException(
                        "Cannot aggregate different retrieval strategies"
                );
            }

            // Validate top K

            if (result.topK() != first.topK()) {
                throw new IllegalArgumentException(
                        "Cannot aggregate different top K configurations"
                );
            }

            // Validate distance threshold

            if (Double.compare(
                    result.maxDistance(),
                    first.maxDistance()
            ) != 0) {

                throw new IllegalArgumentException(
                        "Cannot aggregate different distance thresholds"
                );
            }

            // Validate answerability and rejection outcome

            if (result.answerability() == null
                    || result.rejectionOutcome() == null) {

                throw new IllegalArgumentException(
                        "Answerability and rejection outcome are required"
                );
            }

            RejectionOutcome expectedOutcome =
                    RetrievalMetrics.classifyRejection(
                            result.answerability(),
                            result.selectedChunks()
                    );

            if (result.rejectionOutcome() != expectedOutcome) {
                throw new IllegalArgumentException(
                        "Inconsistent rejection outcome for case: "
                                + result.caseId()
                );
            }

            // Validate retrieval counts

            if (result.selectedChunkCount() > result.topK()
                    || result.selectedChunkCount()
                    > result.rawRetrievedCount()) {

                throw new IllegalArgumentException(
                        "Invalid retrieval counts for case: "
                                + result.caseId()
                );
            }

            validateQualityMetrics(result);
        }
    }

    private static void validateQualityMetrics(
            RetrievalEvaluationResult result
    ) {

        double[] metrics = {

                result.precisionAtK(),
                result.recallAtK(),
                result.reciprocalRankAtK(),
                result.primarySectionAccuracyAt1(),
                result.documentCoverageAtK(),
                result.primarySectionCoverageAtK(),
                result.documentContaminationRatioAtK(),
                result.sectionContaminationRatioAtK()
        };

        if (result.isRetrievalQualityApplicable()) {

            for (double metric : metrics) {

                if (!Double.isFinite(metric)
                        || metric < 0.0
                        || metric > 1.0) {

                    throw new IllegalArgumentException(
                            "Invalid quality metric for case: "
                                    + result.caseId()
                    );
                }
            }

            boolean expectedContamination =
                    result.documentContaminationRatioAtK() > 0.0;

            if (result.documentContaminated()
                    != expectedContamination) {

                throw new IllegalArgumentException(
                        "Inconsistent contamination flag for case: "
                                + result.caseId()
                );
            }

        } else {

            for (double metric : metrics) {

                if (!Double.isNaN(metric)) {

                    throw new IllegalArgumentException(
                            "Quality metrics must be N/A "
                                    + "for unanswerable case: "
                                    + result.caseId()
                    );
                }
            }
        }
    }



}
