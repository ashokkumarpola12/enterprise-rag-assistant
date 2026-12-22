package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.service.SemanticSearchService;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class BaselineRetrievalSelector {

    private final SemanticSearchService semanticSearchService;

    public BaselineRetrievalSelector(
            SemanticSearchService semanticSearchService
    ) {
        this.semanticSearchService =
                Objects.requireNonNull(semanticSearchService);
    }

    public RetrievalSelection select(
            String question,
            int topK,
            double maxDistance
    ) {

        CandidatePool pool = retrieve(question, topK, maxDistance);
        return new RetrievalSelection(pool.rawRetrievedChunks(), pool.acceptedCandidates());
    }

    public CandidatePool retrieve(String question, int candidateK, double maxDistance) {
        validateInputs(question, candidateK, maxDistance);
        List<SemanticSearchResponse> raw = semanticSearchService.search(question, candidateK);
        validateRetrievedChunks(raw, candidateK);
        if (raw.stream().anyMatch(chunk -> chunk.documentId() == null)) {
            throw new IllegalStateException("Missing document ID");
        }
        return new CandidatePool(raw, raw.stream()
                .filter(chunk -> chunk.distance() <= maxDistance).toList());
    }

    private void validateInputs(
            String question,
            int topK,
            double maxDistance
    ) {

        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException(
                    "Question must not be null or blank"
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
                    "Maximum cosine distance must be between 0 and 2"
            );
        }
    }

    private void validateRetrievedChunks(
            List<SemanticSearchResponse> chunks,
            int topK
    ) {

        if (chunks == null) {
            throw new IllegalStateException(
                    "Semantic search returned null"
            );
        }

        if (chunks.size() > topK) {
            throw new IllegalStateException(
                    "Semantic search returned more than top K chunks"
            );
        }

        Set<UUID> retrievedChunkIds = new HashSet<>();

        for (SemanticSearchResponse chunk : chunks) {

            if (chunk == null || chunk.id() == null) {
                throw new IllegalStateException(
                        "Retrieved chunk or chunk ID must not be null"
                );
            }

            if (!retrievedChunkIds.add(chunk.id())) {
                throw new IllegalStateException(
                        "Duplicate physical chunk retrieved: "
                                + chunk.id()
                );
            }

            if (!Double.isFinite(chunk.distance())) {
                throw new IllegalStateException(
                        "Invalid cosine distance for chunk: "
                                + chunk.id()
                );
            }
        }
    }
}
