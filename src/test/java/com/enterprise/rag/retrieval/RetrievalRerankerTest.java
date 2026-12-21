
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
                    new SectionRelevanceScorer(),
                    new DocumentGate()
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
    @Test
    void shouldApplyOnlySemanticScoreForSemanticStrategy() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                RetrievalConfig.defaults(RetrievalStrategy.SEMANTIC)
        );

        RankedChunk ranked = outcome.selectedChunks().getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.0, ranked.documentBoost(), DELTA);
        assertEquals(0.0, ranked.sectionBoost(), DELTA);
        assertEquals(0.80, ranked.finalScore(), DELTA);

        assertEquals(RetrievalStrategy.SEMANTIC, outcome.strategy());
        assertFalse(outcome.gateApplied());
        assertTrue(outcome.gateDecisions().isEmpty());
    }
    @Test
    void shouldApplyOnlySectionBoostForSectionOnlyStrategy() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                RetrievalConfig.defaults(RetrievalStrategy.SECTION_ONLY)
        );

        RankedChunk ranked = outcome.selectedChunks().getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.0, ranked.documentBoost(), DELTA);
        assertEquals(0.20, ranked.sectionBoost(), DELTA);
        assertEquals(1.00, ranked.finalScore(), DELTA);

        assertEquals(RetrievalStrategy.SECTION_ONLY, outcome.strategy());
        assertFalse(outcome.gateApplied());
        assertTrue(outcome.gateDecisions().isEmpty());
    }
    @Test
    void shouldApplyOnlyDocumentBoostForDocumentOnlyStrategy() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                RetrievalConfig.defaults(RetrievalStrategy.DOCUMENT_ONLY)
        );

        RankedChunk ranked = outcome.selectedChunks().getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.24, ranked.documentBoost(), DELTA);
        assertEquals(0.0, ranked.sectionBoost(), DELTA);
        assertEquals(1.04, ranked.finalScore(), DELTA);

        assertEquals(RetrievalStrategy.DOCUMENT_ONLY, outcome.strategy());
        assertFalse(outcome.gateApplied());
        assertTrue(outcome.gateDecisions().isEmpty());
    }
    @Test
    void shouldApplyBothBoostsForCombinedStrategy() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                RetrievalConfig.defaults(RetrievalStrategy.COMBINED)
        );

        RankedChunk ranked = outcome.selectedChunks().getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.24, ranked.documentBoost(), DELTA);
        assertEquals(0.20, ranked.sectionBoost(), DELTA);
        assertEquals(1.24, ranked.finalScore(), DELTA);

        assertEquals(RetrievalStrategy.COMBINED, outcome.strategy());
        assertFalse(outcome.gateApplied());
        assertTrue(outcome.gateDecisions().isEmpty());
    }
    @Test
    void shouldApplyCombinedScoringAndDocumentGate() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                RetrievalConfig.defaults(
                        RetrievalStrategy.COMBINED_DOCUMENT_GATE
                )
        );

        RankedChunk ranked = outcome.selectedChunks().getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.24, ranked.documentBoost(), DELTA);
        assertEquals(0.20, ranked.sectionBoost(), DELTA);
        assertEquals(1.24, ranked.finalScore(), DELTA);

        assertEquals(
                RetrievalStrategy.COMBINED_DOCUMENT_GATE,
                outcome.strategy()
        );

        assertTrue(outcome.gateApplied());
        assertEquals(1, outcome.gateDecisions().size());

        DocumentGate.DocumentDecision decision =
                outcome.gateDecisions().getFirst();

        assertEquals(documentA, decision.documentId());
        assertTrue(decision.admitted());

        assertEquals(
                DocumentGate.DecisionReason.ANCHOR,
                decision.reason()
        );
    }
    @Test
    void shouldApplyConfiguredDocumentWeight() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RetrievalConfig config = new RetrievalConfig(
                RetrievalStrategy.DOCUMENT_ONLY,
                10,
                3,
                0.40,
                0.60,
                1.0,
                RetrievalConfig.GateConfig.defaults()
        );

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                config
        );

        RankedChunk ranked = outcome.selectedChunks().getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.48, ranked.documentBoost(), DELTA);
        assertEquals(0.0, ranked.sectionBoost(), DELTA);
        assertEquals(1.28, ranked.finalScore(), DELTA);
    }
    @Test
    void shouldApplyConfiguredSectionWeight() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.20);

        RetrievalConfig config = new RetrievalConfig(
                RetrievalStrategy.SECTION_ONLY,
                10,
                3,
                0.40,
                0.30,
                2.0,
                RetrievalConfig.GateConfig.defaults()
        );

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                config
        );

        RankedChunk ranked = outcome.selectedChunks().getFirst();

        assertEquals(0.80, ranked.semanticSimilarity(), DELTA);
        assertEquals(0.0, ranked.documentBoost(), DELTA);
        assertEquals(0.40, ranked.sectionBoost(), DELTA);
        assertEquals(1.20, ranked.finalScore(), DELTA);
    }
    @Test
    void shouldProduceSemanticRankingWhenBothWeightsAreZero() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Symptoms", 0.15),
                createCandidate(documentA, "Diagnosis", 0.25),
                createCandidate(documentB, "Diagnosis", 0.20)
        );

        RetrievalConfig zeroWeightConfig = new RetrievalConfig(
                RetrievalStrategy.COMBINED,
                10,
                3,
                0.40,
                0.0,
                0.0,
                RetrievalConfig.GateConfig.defaults()
        );

        RetrievalOutcome combinedOutcome = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                zeroWeightConfig
        );

        RetrievalOutcome semanticOutcome = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                RetrievalConfig.defaults(
                        RetrievalStrategy.SEMANTIC
                )
        );

        assertEquals(
                semanticOutcome.rankedCandidates(),
                combinedOutcome.rankedCandidates()
        );

        assertEquals(
                semanticOutcome.selectedChunks(),
                combinedOutcome.selectedChunks()
        );

        for (RankedChunk ranked : combinedOutcome.selectedChunks()) {

            assertEquals(0.0, ranked.documentBoost(), DELTA);
            assertEquals(0.0, ranked.sectionBoost(), DELTA);

            assertEquals(
                    ranked.semanticSimilarity(),
                    ranked.finalScore(),
                    DELTA
            );
        }
    }
    @Test
    void shouldCaptureCompleteRetrievalOutcome() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Symptoms", 0.15),
                createCandidate(documentA, "Diagnosis", 0.20),
                createCandidate(documentA, "Resolution", 0.25),
                createCandidate(documentB, "Diagnosis", 0.30),
                createCandidate(documentB, "Verification", 0.35)
        );

        RetrievalConfig config =
                RetrievalConfig.defaults(
                        RetrievalStrategy.COMBINED
                );

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                config
        );

        assertEquals(config, outcome.config());

        assertEquals(
                RetrievalStrategy.COMBINED,
                outcome.strategy()
        );

        assertEquals(
                QuestionIntent.DIAGNOSIS,
                outcome.intent()
        );

        assertEquals(5, outcome.acceptedCount());
        assertEquals(5, outcome.rankedCount());
        assertEquals(3, outcome.selectedCount());

        assertEquals(
                candidates,
                outcome.acceptedCandidates()
        );

        assertEquals(
                outcome.rankedCandidates().subList(0, 3),
                outcome.selectedChunks()
        );

        assertTrue(outcome.hasSelectedChunks());
        assertFalse(outcome.gateApplied());
        assertTrue(outcome.gateDecisions().isEmpty());
    }
    @Test
    void shouldReturnValidOutcomeForEmptyAcceptedPool() {

        RetrievalConfig config =
                RetrievalConfig.defaults(
                        RetrievalStrategy.COMBINED_DOCUMENT_GATE
                );

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(),
                config
        );

        assertNotNull(outcome);

        assertEquals(config, outcome.config());

        assertEquals(
                QuestionIntent.DIAGNOSIS,
                outcome.intent()
        );

        assertEquals(0, outcome.acceptedCount());
        assertEquals(0, outcome.rankedCount());
        assertEquals(0, outcome.selectedCount());

        assertTrue(outcome.acceptedCandidates().isEmpty());
        assertTrue(outcome.rankedCandidates().isEmpty());
        assertTrue(outcome.selectedChunks().isEmpty());
        assertTrue(outcome.gateDecisions().isEmpty());

        assertFalse(outcome.hasSelectedChunks());
        assertTrue(outcome.gateApplied());
    }
    @Test
    void shouldApplyDocumentGateBeforeFinalTopK() {

        SemanticSearchResponse anchor =
                createCandidate(documentA, "Symptoms", 0.10);

        SemanticSearchResponse anchorDiagnosis =
                createCandidate(documentA, "Diagnosis", 0.25);

        SemanticSearchResponse rejectedDiagnosis =
                createCandidate(documentB, "Diagnosis", 0.22);

        SemanticSearchResponse rejectedCauses =
                createCandidate(documentB, "Likely causes", 0.23);

        RetrievalConfig config = new RetrievalConfig(
                RetrievalStrategy.COMBINED_DOCUMENT_GATE,
                10,
                2,
                0.40,
                0.30,
                1.0,
                RetrievalConfig.GateConfig.defaults()
        );

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(
                        anchor,
                        anchorDiagnosis,
                        rejectedDiagnosis,
                        rejectedCauses
                ),
                config
        );

        assertEquals(4, outcome.acceptedCount());
        assertEquals(4, outcome.rankedCount());
        assertEquals(2, outcome.selectedCount());

        assertEquals(
                anchorDiagnosis,
                outcome.selectedChunks().get(0).chunk()
        );

        assertEquals(
                anchor,
                outcome.selectedChunks().get(1).chunk()
        );

        assertTrue(
                outcome.rankedCandidates()
                        .indexOf(outcome.selectedChunks().get(1))
                        >= config.finalK()
        );

        assertTrue(
                outcome.rankedCandidates()
                        .indexOf(outcome.selectedChunks().get(1))
                        >= config.finalK()
        );

        assertTrue(
                outcome.selectedChunks().stream()
                        .allMatch(ranked ->
                                documentA.equals(
                                        ranked.chunk().documentId()
                                )
                        )
        );
    }
    @Test
    void shouldNotBackfillFromRejectedDocuments() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Diagnosis", 0.10),
                createCandidate(documentA, "Symptoms", 0.15),
                createCandidate(documentB, "Diagnosis", 0.30),
                createCandidate(documentB, "Resolution", 0.35)
        );

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                RetrievalConfig.defaults(
                        RetrievalStrategy.COMBINED_DOCUMENT_GATE
                )
        );

        assertEquals(4, outcome.acceptedCount());
        assertEquals(4, outcome.rankedCount());
        assertEquals(2, outcome.selectedCount());

        assertTrue(
                outcome.selectedCount()
                        < outcome.config().finalK()
        );

        assertTrue(
                outcome.selectedChunks().stream()
                        .allMatch(ranked ->
                                documentA.equals(
                                        ranked.chunk().documentId()
                                )
                        )
        );

        DocumentGate.DocumentDecision rejectedDocument =
                outcome.gateDecisions().stream()
                        .filter(decision ->
                                documentB.equals(decision.documentId())
                        )
                        .findFirst()
                        .orElseThrow();

        assertFalse(rejectedDocument.admitted());

        assertEquals(
                DocumentGate.DecisionReason.INSUFFICIENT_EVIDENCE,
                rejectedDocument.reason()
        );
    }
    @Test
    void shouldPreserveCombinedScoresWhenDocumentGateIsApplied() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Diagnosis", 0.10),
                createCandidate(documentA, "Symptoms", 0.15),
                createCandidate(documentB, "Diagnosis", 0.30),
                createCandidate(documentB, "Resolution", 0.35)
        );

        RetrievalOutcome combinedOutcome = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                RetrievalConfig.defaults(
                        RetrievalStrategy.COMBINED
                )
        );

        RetrievalOutcome gatedOutcome = reranker.rerank(
                "How do I diagnose replication lag?",
                candidates,
                RetrievalConfig.defaults(
                        RetrievalStrategy.COMBINED_DOCUMENT_GATE
                )
        );

        assertEquals(
                combinedOutcome.rankedCandidates(),
                gatedOutcome.rankedCandidates()
        );

        assertEquals(3, combinedOutcome.selectedCount());
        assertEquals(2, gatedOutcome.selectedCount());

        assertTrue(combinedOutcome.gateDecisions().isEmpty());
        assertFalse(gatedOutcome.gateDecisions().isEmpty());

        for (RankedChunk selected : gatedOutcome.selectedChunks()) {

            assertTrue(
                    combinedOutcome.rankedCandidates()
                            .contains(selected)
            );
        }
    }
    @Test
    void shouldPreserveAcceptedCandidatePoolAcrossAllStrategies() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(documentA, "Symptoms", 0.10),
                createCandidate(documentA, "Diagnosis", 0.20),
                createCandidate(documentA, "Resolution", 0.25),
                createCandidate(documentB, "Diagnosis", 0.30),
                createCandidate(documentB, "Verification", 0.35)
        );

        for (RetrievalStrategy strategy : RetrievalStrategy.values()) {

            RetrievalOutcome outcome = reranker.rerank(
                    "How do I diagnose replication lag?",
                    candidates,
                    RetrievalConfig.defaults(strategy)
            );

            assertEquals(
                    candidates,
                    outcome.acceptedCandidates(),
                    "Accepted pool changed for strategy: " + strategy
            );

            assertEquals(5, outcome.acceptedCount());
            assertEquals(5, outcome.rankedCount());

            assertTrue(outcome.selectedCount() <= 3);

            assertEquals(strategy, outcome.strategy());

            assertTrue(
                    outcome.rankedCandidates().stream()
                            .allMatch(ranked ->
                                    candidates.contains(ranked.chunk())
                            )
            );
        }
    }
    @Test
    void shouldNotReapplyDistanceThresholdInsideReranker() {

        SemanticSearchResponse candidate =
                createCandidate(documentA, "Diagnosis", 0.45);

        RetrievalConfig config =
                RetrievalConfig.defaults(
                        RetrievalStrategy.SEMANTIC
                );

        RetrievalOutcome outcome = reranker.rerank(
                "How do I diagnose replication lag?",
                List.of(candidate),
                config
        );

        assertEquals(0.40, config.maxDistance(), DELTA);

        assertEquals(1, outcome.acceptedCount());
        assertEquals(1, outcome.rankedCount());
        assertEquals(1, outcome.selectedCount());

        assertEquals(
                candidate,
                outcome.selectedChunks().getFirst().chunk()
        );

        assertEquals(
                0.55,
                outcome.selectedChunks().getFirst().finalScore(),
                DELTA
        );
    }
}
