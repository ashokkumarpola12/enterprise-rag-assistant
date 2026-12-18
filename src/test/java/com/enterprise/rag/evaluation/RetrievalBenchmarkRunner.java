
package com.enterprise.rag.evaluation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class RetrievalBenchmarkRunner {

    private final GoldenDatasetLoader datasetLoader;

    private final RetrievalEvaluator retrievalEvaluator;

    public RetrievalBenchmarkRunner(
            GoldenDatasetLoader datasetLoader,
            RetrievalEvaluator retrievalEvaluator
    ) {

        this.datasetLoader = Objects.requireNonNull(
                datasetLoader,
                "Dataset loader must not be null"
        );

        this.retrievalEvaluator = Objects.requireNonNull(
                retrievalEvaluator,
                "Retrieval evaluator must not be null"
        );
    }

    public RetrievalBenchmarkResult run(
            EvaluationSplit split,
            int topK,
            double maxDistance
    ) {

        // Step 1: Validate benchmark configuration

        validateConfiguration(
                split,
                topK,
                maxDistance
        );

        // Step 2: Load questions for requested split

        List<GoldenEvaluationCase> testCases =
                datasetLoader.loadBySplit(split);

        // Step 3: Validate evaluation cases

        validateTestCases(testCases, split);

        // Step 4: Evaluate each question sequentially

        List<RetrievalEvaluationResult> questionResults =
                new ArrayList<>(testCases.size());

        for (GoldenEvaluationCase testCase : testCases) {

            RetrievalEvaluationResult result =
                    retrievalEvaluator.evaluate(
                            testCase,
                            topK,
                            maxDistance
                    );

            questionResults.add(result);
        }

        // Step 5: Aggregate evaluation metrics

        RetrievalEvaluationSummary summary =
                RetrievalMetricsAggregator.aggregate(
                        questionResults
                );

        // Step 6: Return complete benchmark result

        return new RetrievalBenchmarkResult(
                summary,
                questionResults
        );
    }

    private void validateConfiguration(
            EvaluationSplit split,
            int topK,
            double maxDistance
    ) {

        if (split == null) {

            throw new IllegalArgumentException(
                    "Evaluation split must not be null"
            );
        }

        if (split == EvaluationSplit.HELD_OUT) {

            throw new IllegalArgumentException(
                    "Held-out evaluation is reserved "
                            + "for final benchmarking"
            );
        }

        if (topK <= 0) {

            throw new IllegalArgumentException(
                    "Top K must be greater than zero"
            );
        }

        if (!Double.isFinite(maxDistance)
                || maxDistance < 0.0
                || maxDistance > 2.0) {

            throw new IllegalArgumentException(
                    "Maximum cosine distance must "
                            + "be between 0 and 2"
            );
        }
    }

    private void validateTestCases(
            List<GoldenEvaluationCase> testCases,
            EvaluationSplit requestedSplit
    ) {

        if (testCases == null || testCases.isEmpty()) {

            throw new IllegalStateException(
                    "No evaluation cases found for split: "
                            + requestedSplit
            );
        }

        Set<String> caseIds = new HashSet<>();

        for (GoldenEvaluationCase testCase : testCases) {

            if (testCase == null) {

                throw new IllegalStateException(
                        "Evaluation cases must not contain null"
                );
            }

            if (testCase.split() != requestedSplit) {

                throw new IllegalStateException(
                        "Unexpected evaluation split for case: "
                                + testCase.id()
                );
            }

            if (testCase.id() == null
                    || testCase.id().isBlank()) {

                throw new IllegalStateException(
                        "Evaluation case ID must not be "
                                + "null or blank"
                );
            }

            if (!caseIds.add(testCase.id())) {

                throw new IllegalStateException(
                        "Duplicate evaluation case ID: "
                                + testCase.id()
                );
            }

            if (testCase.question() == null
                    || testCase.question().isBlank()) {

                throw new IllegalStateException(
                        "Invalid question for case: "
                                + testCase.id()
                );
            }

            if (testCase.answerability() == null) {

                throw new IllegalStateException(
                        "Missing answerability for case: "
                                + testCase.id()
                );
            }

            if (testCase.expectedDocuments() == null) {

                throw new IllegalStateException(
                        "Missing expected documents for case: "
                                + testCase.id()
                );
            }
        }
    }
}
