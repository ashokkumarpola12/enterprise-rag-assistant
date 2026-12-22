package com.enterprise.rag.evaluation;

import com.enterprise.rag.retrieval.*;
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

    public List<AblationBenchmarkResult> runAblation(EvaluationSplit split,
                                                     BaselineRetrievalSelector provider, RetrievalReranker reranker) {
        validateConfiguration(split, 10, 0.40);
        return runStrategies(split, provider, reranker, java.util.Arrays.stream(
                RetrievalStrategy.values()).map(RetrievalConfig::defaults).toList());
    }

    public AblationBenchmarkResult runFinalHeldOut(RetrievalConfig winner,
                                                   BaselineRetrievalSelector provider, RetrievalReranker reranker) {
        if (!Boolean.getBoolean("rag.benchmark.heldout")) {
            throw new IllegalStateException("Held-out execution requires explicit opt-in");
        }
        return runStrategies(EvaluationSplit.HELD_OUT, provider, reranker, List.of(winner)).getFirst();
    }

    private List<AblationBenchmarkResult> runStrategies(EvaluationSplit split,
                                                        BaselineRetrievalSelector provider, RetrievalReranker reranker,
                                                        List<RetrievalConfig> configs) {
        var cases = datasetLoader.loadBySplit(split);
        validateTestCases(cases, split);
        var first = configs.getFirst();
        var results = new ArrayList<List<AblationBenchmarkResult.QuestionResult>>();
        for (var config : configs) {
            if (config.candidateK() != first.candidateK()
                    || Double.compare(config.maxDistance(), first.maxDistance()) != 0) {
                throw new IllegalArgumentException("Strategies must share candidate retrieval configuration");
            }
            results.add(new ArrayList<>());
        }
        for (var testCase : cases) {
            CandidatePool pool = provider.retrieve(testCase.question(), first.candidateK(), first.maxDistance());
            for (int i = 0; i < configs.size(); i++) {
                var outcome = reranker.rerank(testCase.question(), pool.acceptedCandidates(), configs.get(i));
                var metrics = retrievalEvaluator.evaluate(testCase, pool, outcome);
                results.get(i).add(new AblationBenchmarkResult.QuestionResult(pool, outcome, metrics));
            }
        }
        var benchmarks = new ArrayList<AblationBenchmarkResult>();
        for (int i = 0; i < configs.size(); i++) {
            benchmarks.add(new AblationBenchmarkResult(split, configs.get(i), results.get(i)));
        }
        return List.copyOf(benchmarks);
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
