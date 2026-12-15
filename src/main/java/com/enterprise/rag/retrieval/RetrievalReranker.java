
package com.enterprise.rag.retrieval;

import com.enterprise.rag.dto.SemanticSearchResponse;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Component
public class RetrievalReranker {

    private final QuestionIntentDetector questionIntentDetector;
    private final DocumentRelevanceScorer documentRelevanceScorer;
    private final SectionRelevanceScorer sectionRelevanceScorer;

    public RetrievalReranker(
            QuestionIntentDetector questionIntentDetector,
            DocumentRelevanceScorer documentRelevanceScorer,
            SectionRelevanceScorer sectionRelevanceScorer) {

        this.questionIntentDetector = questionIntentDetector;
        this.documentRelevanceScorer = documentRelevanceScorer;
        this.sectionRelevanceScorer = sectionRelevanceScorer;
    }

    public List<RankedChunk> rerank(
            String question,
            List<SemanticSearchResponse> candidates,
            int finalTopK) {

        if (finalTopK <= 0) {
            throw new IllegalArgumentException(
                    "Final Top K must be greater than zero"
            );
        }

        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        List<SemanticSearchResponse> validCandidates =
                candidates.stream()
                        .filter(Objects::nonNull)
                        .filter(chunk -> chunk.documentId() != null)
                        .filter(chunk -> Double.isFinite(chunk.distance()))
                        .toList();

        if (validCandidates.isEmpty()) {
            return List.of();
        }

        QuestionIntent intent =
                questionIntentDetector.detect(question);

        Map<UUID, Double> documentScores =
                documentRelevanceScorer.score(validCandidates);

        return validCandidates.stream()
                .map(chunk -> {

                    double semanticSimilarity =
                            1.0 - chunk.distance();

                    double documentBoost =
                            documentScores.getOrDefault(
                                    chunk.documentId(),
                                    0.0
                            );

                    double sectionBoost =
                            sectionRelevanceScorer.score(
                                    intent,
                                    chunk.sectionHeading()
                            );

                    double finalScore =
                            semanticSimilarity
                            + documentBoost
                            + sectionBoost;

                    return new RankedChunk(
                            chunk,
                            semanticSimilarity,
                            documentBoost,
                            sectionBoost,
                            finalScore
                    );
                })
                .sorted(
                        Comparator.comparingDouble(
                                RankedChunk::finalScore
                        ).reversed()
                        .thenComparingDouble(
                                ranked -> ranked.chunk().distance()
                        )
                )
                .limit(finalTopK)
                .toList();
    }
}
