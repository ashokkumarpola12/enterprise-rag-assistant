
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;

import java.util.List;

public record RetrievalEvaluationResult(

        // Question identity
        String caseId,
        EvaluationSplit split,
        String category,
        String question,
        Answerability answerability,

        // Benchmark configuration
        String retrievalStrategy,
        int topK,
        double maxDistance,

        // Expected retrieval
        List<DocumentSectionKey> expectedRelevantSections,
        List<DocumentSectionKey> expectedPrimarySections,

        // Actual retrieval
        List<SemanticSearchResponse> rawRetrievedChunks,
        List<SemanticSearchResponse> selectedChunks,

        // Relevance metrics
        double precisionAtK,
        double recallAtK,

        // Ranking metrics
        double reciprocalRankAtK,
        double primarySectionAccuracyAt1,

        // Coverage metrics
        double documentCoverageAtK,
        double primarySectionCoverageAtK,

        // Contamination metrics
        double documentContaminationRatioAtK,
        double sectionContaminationRatioAtK,
        boolean documentContaminated,

        // Rejection outcome
        RejectionOutcome rejectionOutcome

) {

    public RetrievalEvaluationResult {

        expectedRelevantSections =
                List.copyOf(expectedRelevantSections);

        expectedPrimarySections =
                List.copyOf(expectedPrimarySections);

        rawRetrievedChunks =
                List.copyOf(rawRetrievedChunks);

        selectedChunks =
                List.copyOf(selectedChunks);
    }

    public int rawRetrievedCount() {
        return rawRetrievedChunks.size();
    }

    public int selectedChunkCount() {
        return selectedChunks.size();
    }

    public boolean rejected() {
        return selectedChunks.isEmpty();
    }

    public boolean isRetrievalQualityApplicable() {
        return answerability == Answerability.ANSWERABLE
                || answerability == Answerability.PARTIALLY_ANSWERABLE;
    }
}
