package com.enterprise.rag.retrieval;

import com.enterprise.rag.dto.SemanticSearchResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DocumentGateTest {

    private final DocumentGate documentGate =
            new DocumentGate();

    private final RetrievalConfig.GateConfig config =
            RetrievalConfig.GateConfig.defaults();

    private static final UUID PAYMENTS =
            UUID.fromString(
                    "00000000-0000-0000-0000-000000000001"
            );

    private static final UUID POSTGRES =
            UUID.fromString(
                    "00000000-0000-0000-0000-000000000002"
            );

    private static final UUID AUTH =
            UUID.fromString(
                    "00000000-0000-0000-0000-000000000003"
            );

    private static final UUID AKS =
            UUID.fromString(
                    "00000000-0000-0000-0000-000000000004"
            );

    // Test data helper

    private RankedChunk createChunk(
            UUID documentId,
            int chunkIndex,
            double distance,
            double documentBoost,
            double sectionBoost) {

        SemanticSearchResponse chunk =
                new SemanticSearchResponse(
                        UUID.randomUUID(),
                        documentId,
                        chunkIndex,
                        "Sample runbook content",
                        distance,
                        "sample-runbook.md",
                        "Sample Runbook",
                        "Diagnosis"
                );

        double semanticSimilarity = 1.0 - distance;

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
    }

    // Diagnostic decision helper

    private DocumentGate.DocumentDecision findDecision(
            DocumentGate.GateResult result,
            UUID documentId) {

        return result.decisions().stream()
                .filter(decision ->
                        decision.documentId().equals(documentId)
                )
                .findFirst()
                .orElseThrow();
    }

    @Test
    void shouldReturnEmptyResultWhenNoCandidatesExist() {

        DocumentGate.GateResult result =
                documentGate.apply(List.of(), config);

        assertTrue(result.eligibleChunks().isEmpty());
        assertTrue(result.admittedDocuments().isEmpty());
        assertTrue(result.decisions().isEmpty());
    }

    @Test
    void shouldAdmitSingleDocumentAsAnchor() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.20
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(paymentsChunk),
                        config
                );

        assertEquals(1, result.admittedDocuments().size());
        assertTrue(result.admittedDocuments().contains(PAYMENTS));

        assertEquals(
                List.of(paymentsChunk),
                result.eligibleChunks()
        );

        assertEquals(
                DocumentGate.DecisionReason.ANCHOR,
                findDecision(result, PAYMENTS).reason()
        );
    }

    @Test
    void shouldSelectAnchorUsingMinimumDistanceNotFinalScore() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.02
                );

        RankedChunk postgresChunk =
                createChunk(
                        POSTGRES, 1, 0.18, 0.246, 0.20
                );

        assertTrue(
                postgresChunk.finalScore()
                        > paymentsChunk.finalScore()
        );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(postgresChunk, paymentsChunk),
                        config
                );

        assertEquals(
                DocumentGate.DecisionReason.ANCHOR,
                findDecision(result, PAYMENTS).reason()
        );

        assertEquals(
                DocumentGate.DecisionReason.CHALLENGER,
                findDecision(result, POSTGRES).reason()
        );
    }

    @Test
    void shouldAdmitStrongChallengerWithinDistanceGap() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.20
                );

        RankedChunk postgresChunk =
                createChunk(
                        POSTGRES, 1, 0.18, 0.246, 0.10
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(paymentsChunk, postgresChunk),
                        config
                );

        assertEquals(2, result.admittedDocuments().size());

        assertTrue(result.admittedDocuments().contains(PAYMENTS));
        assertTrue(result.admittedDocuments().contains(POSTGRES));

        assertTrue(findDecision(result, POSTGRES).admitted());

        assertEquals(
                DocumentGate.DecisionReason.CHALLENGER,
                findDecision(result, POSTGRES).reason()
        );
    }

    @Test
    void shouldRejectWeakChallenger() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.20
                );

        RankedChunk aksChunk =
                createChunk(
                        AKS, 1, 0.32, 0.204, 0.20
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(paymentsChunk, aksChunk),
                        config
                );

        assertEquals(1, result.admittedDocuments().size());

        assertFalse(result.admittedDocuments().contains(AKS));

        assertFalse(findDecision(result, AKS).admitted());

        assertEquals(
                DocumentGate.DecisionReason.INSUFFICIENT_EVIDENCE,
                findDecision(result, AKS).reason()
        );

        assertEquals(
                List.of(paymentsChunk),
                result.eligibleChunks()
        );
    }
    @Test
    void shouldAdmitDocumentThroughRescue() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.10
                );

        RankedChunk postgresChunk =
                createChunk(
                        POSTGRES, 1, 0.23, 0.231, 0.20
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(paymentsChunk, postgresChunk),
                        config
                );

        assertEquals(2, result.admittedDocuments().size());

        assertTrue(
                result.admittedDocuments().contains(POSTGRES)
        );

        assertTrue(findDecision(result, POSTGRES).admitted());

        assertEquals(
                DocumentGate.DecisionReason.RESCUE,
                findDecision(result, POSTGRES).reason()
        );
    }
    @Test
    void shouldRejectRescueWhenSectionBoostIsInsufficient() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.02
                );

        RankedChunk postgresChunk =
                createChunk(
                        POSTGRES, 1, 0.23, 0.231, 0.15
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(postgresChunk, paymentsChunk),
                        config
                );

        assertFalse(
                result.admittedDocuments().contains(POSTGRES)
        );

        assertFalse(findDecision(result, POSTGRES).admitted());

        assertEquals(
                DocumentGate.DecisionReason.INSUFFICIENT_EVIDENCE,
                findDecision(result, POSTGRES).reason()
        );
    }
    @Test
    void shouldRejectRescueWhenFinalScoreIsInsufficient() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.20
                );

        RankedChunk postgresChunk =
                createChunk(
                        POSTGRES, 1, 0.23, 0.231, 0.20
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(paymentsChunk, postgresChunk),
                        config
                );

        assertFalse(
                result.admittedDocuments().contains(POSTGRES)
        );

        assertFalse(findDecision(result, POSTGRES).admitted());

        assertEquals(
                DocumentGate.DecisionReason.INSUFFICIENT_EVIDENCE,
                findDecision(result, POSTGRES).reason()
        );
    }
    @Test
    void shouldRejectRescueWhenEvidenceIsSpreadAcrossChunks() {

        RankedChunk paymentsChunk =
                createChunk(
                        PAYMENTS, 1, 0.15, 0.255, 0.02
                );

        RankedChunk postgresChunk1 =
                createChunk(
                        POSTGRES, 1, 0.23, 0.231, 0.10
                );

        RankedChunk postgresChunk2 =
                createChunk(
                        POSTGRES, 2, 0.28, 0.231, 0.20
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(
                                postgresChunk2,
                                paymentsChunk,
                                postgresChunk1
                        ),
                        config
                );

        assertEquals(1, result.admittedDocuments().size());

        assertFalse(
                result.admittedDocuments().contains(POSTGRES)
        );

        assertFalse(findDecision(result, POSTGRES).admitted());

        assertEquals(
                DocumentGate.DecisionReason.INSUFFICIENT_EVIDENCE,
                findDecision(result, POSTGRES).reason()
        );

        assertEquals(
                List.of(paymentsChunk),
                result.eligibleChunks()
        );
    }
    @Test
    void shouldEnforceMaximumDocumentLimit() {

        RankedChunk paymentsChunk =
                createChunk(PAYMENTS, 1, 0.15, 0.255, 0.20);

        RankedChunk postgresChunk =
                createChunk(POSTGRES, 1, 0.18, 0.246, 0.20);

        RankedChunk authChunk =
                createChunk(AUTH, 1, 0.19, 0.243, 0.10);

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(
                                paymentsChunk,
                                postgresChunk,
                                authChunk
                        ),
                        config
                );

        assertEquals(2, result.admittedDocuments().size());

        assertTrue(result.admittedDocuments().contains(PAYMENTS));
        assertTrue(result.admittedDocuments().contains(POSTGRES));
        assertFalse(result.admittedDocuments().contains(AUTH));

        assertEquals(
                DocumentGate.DecisionReason.DOCUMENT_LIMIT_REACHED,
                findDecision(result, AUTH).reason()
        );
    }
    @Test
    void shouldPrioritizeNormalChallengerOverRescue() {

        RankedChunk paymentsChunk =
                createChunk(PAYMENTS, 1, 0.15, 0.255, 0.02);

        RankedChunk postgresChunk =
                createChunk(POSTGRES, 1, 0.18, 0.246, 0.05);

        RankedChunk authChunk =
                createChunk(AUTH, 1, 0.23, 0.231, 0.20);

        assertTrue(
                authChunk.finalScore()
                        > postgresChunk.finalScore()
        );

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(
                                authChunk,
                                paymentsChunk,
                                postgresChunk
                        ),
                        config
                );

        assertTrue(result.admittedDocuments().contains(PAYMENTS));
        assertTrue(result.admittedDocuments().contains(POSTGRES));
        assertFalse(result.admittedDocuments().contains(AUTH));

        assertEquals(
                DocumentGate.DecisionReason.CHALLENGER,
                findDecision(result, POSTGRES).reason()
        );

        assertEquals(
                DocumentGate.DecisionReason.DOCUMENT_LIMIT_REACHED,
                findDecision(result, AUTH).reason()
        );
    }
    @Test
    void shouldBreakChallengerTiesUsingDocumentId() {

        RankedChunk paymentsChunk =
                createChunk(PAYMENTS, 1, 0.15, 0.255, 0.20);

        RankedChunk postgresChunk =
                createChunk(POSTGRES, 1, 0.18, 0.246, 0.20);

        RankedChunk authChunk =
                createChunk(AUTH, 1, 0.18, 0.246, 0.20);

        DocumentGate.GateResult firstResult =
                documentGate.apply(
                        List.of(
                                paymentsChunk,
                                authChunk,
                                postgresChunk
                        ),
                        config
                );

        DocumentGate.GateResult secondResult =
                documentGate.apply(
                        List.of(
                                paymentsChunk,
                                postgresChunk,
                                authChunk
                        ),
                        config
                );

        assertEquals(
                firstResult.admittedDocuments(),
                secondResult.admittedDocuments()
        );

        assertTrue(
                firstResult.admittedDocuments().contains(POSTGRES)
        );

        assertFalse(
                firstResult.admittedDocuments().contains(AUTH)
        );

        assertEquals(
                firstResult.decisions(),
                secondResult.decisions()
        );
    }
    @Test
    void shouldAdmitOnlyAnchorWhenMaxDocumentsIsOne() {

        RetrievalConfig.GateConfig singleDocumentConfig =
                new RetrievalConfig.GateConfig(
                        1,
                        0.05,
                        0.10,
                        0.20,
                        0.05
                );

        RankedChunk paymentsChunk =
                createChunk(PAYMENTS, 1, 0.15, 0.255, 0.20);

        RankedChunk postgresChunk =
                createChunk(POSTGRES, 1, 0.18, 0.246, 0.20);

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(paymentsChunk, postgresChunk),
                        singleDocumentConfig
                );

        assertEquals(1, result.admittedDocuments().size());

        assertTrue(result.admittedDocuments().contains(PAYMENTS));
        assertFalse(result.admittedDocuments().contains(POSTGRES));

        assertEquals(
                DocumentGate.DecisionReason.DOCUMENT_LIMIT_REACHED,
                findDecision(result, POSTGRES).reason()
        );

        assertEquals(
                List.of(paymentsChunk),
                result.eligibleChunks()
        );
    }
    @Test
    void shouldPreserveOriginalRankingOrder() {

        RankedChunk paymentsChunk1 =
                createChunk(PAYMENTS, 1, 0.15, 0.255, 0.02);

        RankedChunk paymentsChunk2 =
                createChunk(PAYMENTS, 2, 0.17, 0.255, 0.20);

        RankedChunk postgresChunk =
                createChunk(POSTGRES, 1, 0.18, 0.246, 0.20);

        RankedChunk aksChunk =
                createChunk(AKS, 1, 0.32, 0.204, 0.20);

        List<RankedChunk> rankedCandidates =
                List.of(
                        paymentsChunk2,
                        postgresChunk,
                        paymentsChunk1,
                        aksChunk
                );

        DocumentGate.GateResult result =
                documentGate.apply(
                        rankedCandidates,
                        config
                );

        assertEquals(
                List.of(
                        paymentsChunk2,
                        postgresChunk,
                        paymentsChunk1
                ),
                result.eligibleChunks()
        );
    }
    @Test
    void shouldNotBackfillFromRejectedDocuments() {

        RankedChunk paymentsChunk1 =
                createChunk(PAYMENTS, 1, 0.15, 0.255, 0.20);

        RankedChunk paymentsChunk2 =
                createChunk(PAYMENTS, 2, 0.19, 0.255, 0.10);

        RankedChunk postgresChunk =
                createChunk(POSTGRES, 1, 0.31, 0.207, 0.20);

        RankedChunk aksChunk =
                createChunk(AKS, 1, 0.35, 0.195, 0.20);

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(
                                paymentsChunk1,
                                paymentsChunk2,
                                postgresChunk,
                                aksChunk
                        ),
                        config
                );

        assertEquals(1, result.admittedDocuments().size());

        assertEquals(2, result.eligibleChunks().size());

        assertEquals(
                List.of(paymentsChunk1, paymentsChunk2),
                result.eligibleChunks()
        );

        assertFalse(result.admittedDocuments().contains(POSTGRES));
        assertFalse(result.admittedDocuments().contains(AKS));
    }
    @Test
    void shouldAdmitChallengerAtDistanceGapBoundary() {

        RankedChunk paymentsChunk =
                createChunk(PAYMENTS, 1, 0.15, 0.255, 0.20);

        RankedChunk postgresChunk =
                createChunk(POSTGRES, 1, 0.20, 0.240, 0.10);

        DocumentGate.GateResult result =
                documentGate.apply(
                        List.of(paymentsChunk, postgresChunk),
                        config
                );

        assertTrue(
                result.admittedDocuments().contains(POSTGRES)
        );

        assertEquals(
                DocumentGate.DecisionReason.CHALLENGER,
                findDecision(result, POSTGRES).reason()
        );

        assertEquals(
                0.05,
                findDecision(result, POSTGRES).distanceGap(),
                1e-9
        );
    }
}