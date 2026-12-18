
package com.enterprise.rag.evaluation;

public record RetrievalEvaluationSummary(

        // Evaluation configuration
        EvaluationSplit split,
        String retrievalStrategy,
        int topK,
        double maxDistance,

        // Dataset distribution
        int totalQuestions,
        int answerableQuestions,
        int partiallyAnswerableQuestions,
        int unanswerableQuestions,
        int qualityApplicableQuestions,

        // Retrieval statistics
        int totalRawRetrievedChunks,
        int totalSelectedChunks,
        double meanRawRetrievedChunks,
        double meanSelectedChunks,

        // Relevance metrics
        double meanPrecisionAtK,
        double meanRecallAtK,

        // Ranking metrics
        double meanReciprocalRankAtK,
        double primarySectionAccuracyAt1,

        // Coverage metrics
        double meanDocumentCoverageAtK,
        double meanPrimarySectionCoverageAtK,

        // Contamination metrics
        double meanDocumentContaminationRatioAtK,
        double meanSectionContaminationRatioAtK,
        int documentContaminatedQuestions,
        double documentContaminationRate,

        // Rejection outcome counts
        int correctAcceptanceCount,
        int falseAcceptanceCount,
        int correctRejectionCount,
        int falseRejectionCount,

        // Rejection outcome rates
        double correctAcceptanceRate,
        double falseAcceptanceRate,
        double correctRejectionRate,
        double falseRejectionRate

) {

    public int expectedAcceptanceQuestions() {

        return answerableQuestions
                + partiallyAnswerableQuestions;
    }

    public int expectedRejectionQuestions() {

        return unanswerableQuestions;
    }

    public int acceptedQuestions() {

        return correctAcceptanceCount
                + falseAcceptanceCount;
    }

    public int rejectedQuestions() {

        return correctRejectionCount
                + falseRejectionCount;
    }

    public int totalFilteredChunks() {

        return totalRawRetrievedChunks
                - totalSelectedChunks;
    }

    public double rejectionDecisionAccuracy() {

        if (totalQuestions == 0) {
            return Double.NaN;
        }

        return (double) (
                correctAcceptanceCount
                        + correctRejectionCount
        ) / totalQuestions;
    }
}
