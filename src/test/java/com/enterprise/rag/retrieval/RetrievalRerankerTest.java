
package com.enterprise.rag.retrieval;

import com.enterprise.rag.dto.SemanticSearchResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RetrievalRerankerTest {

    private static final double DELTA = 0.000001;

    private final UUID documentA = UUID.randomUUID();
    private final UUID documentB = UUID.randomUUID();

    private final RetrievalReranker reranker =
            new RetrievalReranker(
                    new QuestionIntentDetector(),
                    new DocumentRelevanceScorer(),
                    new SectionRelevanceScorer()
            );

    @Test
    void shouldCalculateCombinedScoreCorrectly() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                3
        );

        assertEquals(1, results.size());

        RankedChunk ranked = results.getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.24, ranked.documentBoost(), DELTA);
        assertEquals(0.20, ranked.sectionBoost(), DELTA);
        assertEquals(1.24, ranked.finalScore(), DELTA);
    }

    @Test
    void shouldPromoteIntentRelevantSection() {

        SemanticSearchResponse symptoms =
                createCandidate(documentA, "Symptoms", 0.20);

        SemanticSearchResponse diagnosis =
                createCandidate(documentA, "Diagnosis", 0.30);

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(symptoms, diagnosis),
                3
        );

        assertEquals(diagnosis, results.getFirst().chunk());
        assertEquals(symptoms, results.get(1).chunk());
    }

    @Test
    void shouldFavorStrongerMatchingDocument() {

        SemanticSearchResponse strongMatch =
                createCandidate(documentA, "Symptoms", 0.10);

        SemanticSearchResponse diagnosisA =
                createCandidate(documentA, "Diagnosis", 0.30);

        SemanticSearchResponse diagnosisB =
                createCandidate(documentB, "Diagnosis", 0.30);

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(diagnosisB, diagnosisA, strongMatch),
                3
        );

        RankedChunk rankedA = results.stream()
                .filter(r -> r.chunk().equals(diagnosisA))
                .findFirst()
                .orElseThrow();

        RankedChunk rankedB = results.stream()
                .filter(r -> r.chunk().equals(diagnosisB))
                .findFirst()
                .orElseThrow();

        assertEquals(0.27, rankedA.documentBoost(), DELTA);
        assertEquals(0.21, rankedB.documentBoost(), DELTA);

        assertTrue(rankedA.finalScore() > rankedB.finalScore());
        assertTrue(results.indexOf(rankedA) < results.indexOf(rankedB));
    }

    @Test
    void shouldSortByFinalScoreDescending() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Verification", 0.35),
                createCandidate(documentA, "Diagnosis", 0.25),
                createCandidate(documentB, "Symptoms", 0.20)
        );

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                3
        );

        for (int i = 0; i < results.size() - 1; i++) {

            assertTrue(
                    results.get(i).finalScore()
                    >= results.get(i + 1).finalScore()
            );
        }
    }

    @Test
    void shouldBreakScoreTieUsingLowerDistance() {

        SemanticSearchResponse diagnosis =
                createCandidate(documentA, "Diagnosis", 0.20);

        SemanticSearchResponse verification =
                createCandidate(documentA, "Verification", 0.0);

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(diagnosis, verification),
                2
        );

        assertEquals(
                results.get(0).finalScore(),
                results.get(1).finalScore()
        );

        assertEquals(verification, results.getFirst().chunk());
        assertEquals(diagnosis, results.get(1).chunk());
    }

    @Test
    void shouldReturnOnlyRequestedTopK() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Symptoms", 0.20),
                createCandidate(documentA, "Diagnosis", 0.25),
                createCandidate(documentA, "Resolution", 0.30),
                createCandidate(documentB, "Diagnosis", 0.35),
                createCandidate(documentB, "Verification", 0.40)
        );

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                3
        );

        assertEquals(3, results.size());

        List<RankedChunk> allRanked = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                5
        );

        assertEquals(allRanked.subList(0, 3), results);
    }

    @Test
    void shouldReturnAllCandidatesWhenFewerThanTopK() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Diagnosis", 0.20),
                createCandidate(documentA, "Symptoms", 0.25)
        );

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                5
        );

        assertEquals(2, results.size());
    }

    @Test
    void shouldPreserveOriginalChunkInformation() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.25);

        RankedChunk ranked = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                3
        ).getFirst();

        assertSame(candidate, ranked.chunk());
        assertEquals(0.25, ranked.chunk().distance(), DELTA);
        assertEquals(documentA, ranked.chunk().documentId());
        assertEquals("Diagnosis", ranked.chunk().sectionHeading());
    }

    @Test
    void shouldNotApplySectionBoostForGeneralIntent() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RankedChunk ranked = reranker.rerank(
                "Tell me about PostgreSQL",
                List.of(candidate),
                3
        ).getFirst();

        assertEquals(0.0, ranked.sectionBoost(), DELTA);
        assertEquals(1.04, ranked.finalScore(), DELTA);
    }

    @Test
    void shouldHandleMissingSectionMetadata() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, null, 0.20);

        RankedChunk ranked = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                3
        ).getFirst();

        assertEquals(0.0, ranked.sectionBoost(), DELTA);
        assertEquals(0.24, ranked.documentBoost(), DELTA);
        assertEquals(1.04, ranked.finalScore(), DELTA);
    }

    @Test
    void shouldReturnEmptyListForEmptyCandidates() {

        assertTrue(
                reranker.rerank("Sample question", List.of(), 3)
                        .isEmpty()
        );
    }

    @Test
    void shouldReturnEmptyListForNullCandidates() {

        assertTrue(
                reranker.rerank("Sample question", null, 3)
                        .isEmpty()
        );
    }

    @Test
    void shouldIgnoreInvalidCandidates() {

        SemanticSearchResponse valid =
                createCandidate(documentA, "Diagnosis", 0.20);

        List<SemanticSearchResponse> candidates = Arrays.asList(
                null,
                createCandidate(null, "Diagnosis", 0.10),
                createCandidate(documentB, "Diagnosis", Double.NaN),
                createCandidate(documentB, "Diagnosis",
                        Double.POSITIVE_INFINITY),
                valid
        );

        List<RankedChunk> results = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                3
        );

        assertEquals(1, results.size());
        assertEquals(valid, results.getFirst().chunk());
    }

    @Test
    void shouldReturnEmptyListWhenAllCandidatesAreInvalid() {

        List<SemanticSearchResponse> candidates = Arrays.asList(
                null,
                createCandidate(null, "Diagnosis", 0.10),
                createCandidate(documentA, "Diagnosis", Double.NaN)
        );

        assertTrue(
                reranker.rerank("Sample question", candidates, 3)
                        .isEmpty()
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void shouldRejectInvalidTopK(int finalTopK) {

        assertThrows(
                IllegalArgumentException.class,
                () -> reranker.rerank(
                        "Sample question",
                        List.of(),
                        finalTopK
                )
        );
    }

    private SemanticSearchResponse createCandidate(
            UUID documentId,
            String sectionHeading,
            double distance) {

        return new SemanticSearchResponse(
                UUID.randomUUID(),
                documentId,
                0,
                "Sample chunk content",
                distance,
                "sample-runbook.md",
                "Sample Runbook",
                sectionHeading
        );
    }
}
