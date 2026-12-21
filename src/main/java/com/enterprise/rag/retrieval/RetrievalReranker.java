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

    private static final double BASE_DOCUMENT_WEIGHT = 0.30;

    private final QuestionIntentDetector questionIntentDetector;
    private final DocumentRelevanceScorer documentRelevanceScorer;
    private final SectionRelevanceScorer sectionRelevanceScorer;
    private final DocumentGate documentGate;

    public RetrievalReranker(
            QuestionIntentDetector questionIntentDetector,
            DocumentRelevanceScorer documentRelevanceScorer,
            SectionRelevanceScorer sectionRelevanceScorer,
            DocumentGate documentGate) {

        this.questionIntentDetector = questionIntentDetector;
        this.documentRelevanceScorer = documentRelevanceScorer;
        this.sectionRelevanceScorer = sectionRelevanceScorer;
        this.documentGate = documentGate;
    }

    // Backward-compatible retrieval method.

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

        int candidateK = Math.max(
                candidates.size(),
                finalTopK
        );

        RetrievalConfig config = new RetrievalConfig(
                RetrievalStrategy.COMBINED,
                candidateK,
                finalTopK,
                0.40,
                BASE_DOCUMENT_WEIGHT,
                1.0,
                RetrievalConfig.GateConfig.defaults()
        );

        return rerank(question, candidates, config)
                .selectedChunks();
    }

    // Strategy-aware retrieval method.

    public RetrievalOutcome rerank(
            String question,
            List<SemanticSearchResponse> acceptedCandidates,
            RetrievalConfig config) {

        Objects.requireNonNull(
                config,
                "Retrieval configuration must not be null"
        );

        List<SemanticSearchResponse> validCandidates =
                validateCandidates(acceptedCandidates);

        QuestionIntent intent =
                questionIntentDetector.detect(question);

        if (validCandidates.isEmpty()) {

            return new RetrievalOutcome(
                    config,
                    intent,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of()
            );
        }

        // Step 1: Determine active scoring components.

        boolean documentEnabled =
                usesDocumentBoost(config.strategy());

        boolean sectionEnabled =
                usesSectionBoost(config.strategy());

        // Step 2: Calculate document-level relevance.

        Map<UUID, Double> documentScores =
                documentEnabled
                        ? documentRelevanceScorer.score(
                        validCandidates
                )
                        : Map.of();

        // Step 3: Score and rank all accepted candidates.

        List<RankedChunk> rankedCandidates =
                validCandidates.stream()
                        .map(chunk -> {

                            double semanticSimilarity =
                                    1.0 - chunk.distance();

                            double documentBoost =
                                    documentEnabled
                                            ? documentScores.getOrDefault(
                                            chunk.documentId(),
                                            0.0
                                    ) * (
                                            config.documentWeight()
                                            / BASE_DOCUMENT_WEIGHT
                                    )
                                            : 0.0;

                            double sectionBoost =
                                    sectionEnabled
                                            ? sectionRelevanceScorer.score(
                                            intent,
                                            chunk.sectionHeading()
                                    ) * config.sectionWeight()
                                            : 0.0;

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
                        .toList();

        // Step 4: Apply document gating when enabled.

        List<RankedChunk> eligibleChunks =
                rankedCandidates;

        List<DocumentGate.DocumentDecision> gateDecisions =
                List.of();

        if (config.strategy()
                == RetrievalStrategy.COMBINED_DOCUMENT_GATE) {

            DocumentGate.GateResult gateResult =
                    documentGate.apply(
                            rankedCandidates,
                            config.gateConfig()
                    );

            eligibleChunks = gateResult.eligibleChunks();

            gateDecisions = gateResult.decisions();
        }

        // Step 5: Apply final K without backfill.

        List<RankedChunk> selectedChunks =
                eligibleChunks.stream()
                        .limit(config.finalK())
                        .toList();

        // Step 6: Return complete retrieval diagnostics.

        return new RetrievalOutcome(
                config,
                intent,
                validCandidates,
                rankedCandidates,
                selectedChunks,
                gateDecisions
        );
    }

    private List<SemanticSearchResponse> validateCandidates(
            List<SemanticSearchResponse> candidates) {

        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        return candidates.stream()
                .filter(Objects::nonNull)
                .filter(chunk -> chunk.documentId() != null)
                .filter(chunk -> Double.isFinite(chunk.distance()))
                .toList();
    }

    private boolean usesDocumentBoost(
            RetrievalStrategy strategy) {

        return switch (strategy) {

            case DOCUMENT_ONLY,
                 COMBINED,
                 COMBINED_DOCUMENT_GATE -> true;

            case SEMANTIC,
                 SECTION_ONLY -> false;
        };
    }

    private boolean usesSectionBoost(
            RetrievalStrategy strategy) {

        return switch (strategy) {

            case SECTION_ONLY,
                 COMBINED,
                 COMBINED_DOCUMENT_GATE -> true;

            case SEMANTIC,
                 DOCUMENT_ONLY -> false;
        };
    }
}