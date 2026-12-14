
package com.enterprise.rag.retrieval;

import com.enterprise.rag.dto.SemanticSearchResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DocumentRelevanceScorerTest {

    private final DocumentRelevanceScorer scorer =
            new DocumentRelevanceScorer();

    private static final double DELTA = 0.000001;

    private final UUID documentA = UUID.randomUUID();
    private final UUID documentB = UUID.randomUUID();
    private final UUID documentC = UUID.randomUUID();

    @Test
    void shouldCalculateBoostForSingleChunk() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, 0.20)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(1, scores.size());
        assertEquals(0.24, scores.get(documentA), DELTA);
    }

    @Test
    void shouldUseMinimumDistanceForSameDocument() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, 0.35),
                createCandidate(documentA, 0.20),
                createCandidate(documentA, 0.30)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(1, scores.size());
        assertEquals(0.24, scores.get(documentA), DELTA);
    }

    @Test
    void shouldCalculateIndependentBoostsForMultipleDocuments() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, 0.35),
                createCandidate(documentB, 0.30),
                createCandidate(documentA, 0.10),
                createCandidate(documentC, 0.40),
                createCandidate(documentB, 0.25)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(3, scores.size());

        assertEquals(0.270, scores.get(documentA), DELTA);
        assertEquals(0.225, scores.get(documentB), DELTA);
        assertEquals(0.180, scores.get(documentC), DELTA);
    }

    @Test
    void shouldProduceSameScoresRegardlessOfCandidateOrder() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, 0.35),
                createCandidate(documentB, 0.30),
                createCandidate(documentA, 0.10)
        );

        Map<UUID, Double> originalScores =
                scorer.score(candidates);

        Map<UUID, Double> reversedScores =
                scorer.score(candidates.reversed());

        assertEquals(originalScores, reversedScores);
    }

    @Test
    void shouldReturnEmptyMapForEmptyCandidates() {

        assertTrue(scorer.score(List.of()).isEmpty());
    }

    @Test
    void shouldReturnEmptyMapForNullCandidates() {

        assertTrue(scorer.score(null).isEmpty());
    }

    @Test
    void shouldIgnoreNullCandidate() {

        List<SemanticSearchResponse> candidates =
                Arrays.asList(
                        null,
                        createCandidate(documentA, 0.20)
                );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(1, scores.size());
        assertEquals(0.24, scores.get(documentA), DELTA);
    }

    @Test
    void shouldIgnoreCandidateWithMissingDocumentId() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(null, 0.10),
                createCandidate(documentA, 0.20)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(1, scores.size());
        assertFalse(scores.containsKey(null));
        assertEquals(0.24, scores.get(documentA), DELTA);
    }

    @ParameterizedTest
    @ValueSource(doubles = {
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldIgnoreNonFiniteDistances(double distance) {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, distance),
                createCandidate(documentB, 0.20)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(1, scores.size());
        assertFalse(scores.containsKey(documentA));
        assertEquals(0.24, scores.get(documentB), DELTA);
    }

    @ParameterizedTest
    @ValueSource(doubles = {1.0, 1.5, 2.0})
    void shouldReturnZeroForNonPositiveSimilarity(
            double distance) {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, distance)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(0.0, scores.get(documentA), DELTA);
    }

    @Test
    void shouldAssignEqualBoostsForEqualMinimumDistances() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, 0.20),
                createCandidate(documentB, 0.20)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(2, scores.size());

        assertEquals(
                scores.get(documentA),
                scores.get(documentB),
                DELTA
        );
    }

    @Test
    void shouldReturnMaximumBoostForZeroDistance() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, 0.0)
        );

        Map<UUID, Double> scores = scorer.score(candidates);

        assertEquals(0.30, scores.get(documentA), DELTA);
    }

    private SemanticSearchResponse createCandidate(
            UUID documentId,
            double distance) {

        return new SemanticSearchResponse(
                UUID.randomUUID(),
                documentId,
                0,
                "Sample chunk content",
                distance,
                "sample-runbook.md",
                "Sample Runbook",
                "Diagnosis"
        );
    }
}
