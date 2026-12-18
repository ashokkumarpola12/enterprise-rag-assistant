
package com.enterprise.rag.evaluation;

import java.util.List;
import java.util.Objects;

public record RetrievalBenchmarkResult(

        RetrievalEvaluationSummary summary,

        List<RetrievalEvaluationResult> questionResults

) {

    public RetrievalBenchmarkResult {

        Objects.requireNonNull(
                summary,
                "Benchmark summary must not be null"
        );

        Objects.requireNonNull(
                questionResults,
                "Question results must not be null"
        );

        questionResults = List.copyOf(questionResults);

        if (questionResults.isEmpty()) {

            throw new IllegalArgumentException(
                    "Question results must not be empty"
            );
        }

        if (summary.totalQuestions() != questionResults.size()) {

            throw new IllegalArgumentException(
                    "Summary question count does not match "
                            + "individual evaluation results"
            );
        }

        for (RetrievalEvaluationResult result : questionResults) {

            if (result.split() != summary.split()
                    || !Objects.equals(
                            result.retrievalStrategy(),
                            summary.retrievalStrategy()
                    )
                    || result.topK() != summary.topK()
                    || Double.compare(
                            result.maxDistance(),
                            summary.maxDistance()
                    ) != 0) {

                throw new IllegalArgumentException(
                        "Question result configuration does not "
                                + "match benchmark summary: "
                                + result.caseId()
                );
            }
        }
    }

    public int totalQuestions() {

        return questionResults.size();
    }

    public List<RetrievalEvaluationResult> falseRejections() {

        return resultsByOutcome(
                RejectionOutcome.FALSE_REJECTION
        );
    }

    public List<RetrievalEvaluationResult> falseAcceptances() {

        return resultsByOutcome(
                RejectionOutcome.FALSE_ACCEPTANCE
        );
    }

    public List<RetrievalEvaluationResult> contaminatedQuestions() {

        return questionResults.stream()
                .filter(
                        RetrievalEvaluationResult
                                ::isRetrievalQualityApplicable
                )
                .filter(
                        RetrievalEvaluationResult
                                ::documentContaminated
                )
                .toList();
    }

    private List<RetrievalEvaluationResult> resultsByOutcome(
            RejectionOutcome outcome
    ) {

        return questionResults.stream()
                .filter(result ->
                        result.rejectionOutcome() == outcome
                )
                .toList();
    }
}
