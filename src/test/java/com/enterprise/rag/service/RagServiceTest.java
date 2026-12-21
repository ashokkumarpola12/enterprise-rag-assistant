package com.enterprise.rag.service;

import com.enterprise.rag.dto.RagAnswerResponse;
import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.retrieval.DocumentGate;
import com.enterprise.rag.retrieval.DocumentRelevanceScorer;
import com.enterprise.rag.retrieval.QuestionIntentDetector;
import com.enterprise.rag.retrieval.RetrievalReranker;
import com.enterprise.rag.retrieval.RetrievalStrategy;
import com.enterprise.rag.retrieval.SectionRelevanceScorer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.mockito.ArgumentCaptor;
import com.enterprise.rag.dto.RagSourceResponse;

class RagServiceTest {

    private static final String QUESTION =
            "How do I diagnose replication lag?";

    private static final String NO_CONTEXT_ANSWER =
            "I couldn't find relevant information in the knowledge base.";

    private final UUID documentA = UUID.randomUUID();
    private final UUID documentB = UUID.randomUUID();

    private SemanticSearchService semanticSearchService;
    private AnswerGenerationService answerGenerationService;

    private RagService ragService;

    @BeforeEach
    void setUp() {

        semanticSearchService =
                mock(SemanticSearchService.class);

        answerGenerationService =
                mock(AnswerGenerationService.class);

        RetrievalReranker retrievalReranker =
                new RetrievalReranker(
                        new QuestionIntentDetector(),
                        new DocumentRelevanceScorer(),
                        new SectionRelevanceScorer(),
                        new DocumentGate()
                );

        ragService = new RagService(
                semanticSearchService,
                answerGenerationService,
                retrievalReranker
        );

        ReflectionTestUtils.setField(
                ragService,
                "maxDistance",
                0.40
        );

        ReflectionTestUtils.setField(
                ragService,
                "candidateTopK",
                10
        );

        ReflectionTestUtils.setField(
                ragService,
                "finalTopK",
                3
        );

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.COMBINED
        );
    }

    @Test
    void shouldRejectNullQuestion() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ragService.answerQuestion(null)
                );

        assertEquals(
                "Question cannot be null or blank",
                exception.getMessage()
        );

        verifyNoInteractions(semanticSearchService);
        verifyNoInteractions(answerGenerationService);
    }

    @Test
    void shouldRejectBlankQuestion() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> ragService.answerQuestion("   ")
                );

        assertEquals(
                "Question cannot be null or blank",
                exception.getMessage()
        );

        verifyNoInteractions(semanticSearchService);
        verifyNoInteractions(answerGenerationService);
    }

    @Test
    void shouldAbstainWhenSearchReturnsNoCandidates() {

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(List.of());

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        assertNotNull(response);

        assertEquals(QUESTION, response.question());

        assertEquals(
                NO_CONTEXT_ANSWER,
                response.answer()
        );

        assertTrue(response.sources().isEmpty());

        verify(semanticSearchService, times(1))
                .search(QUESTION, 10);

        verifyNoInteractions(answerGenerationService);
    }

    @Test
    void shouldAbstainWhenAllCandidatesExceedDistanceThreshold() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.45
                ),
                createCandidate(
                        documentB,
                        "Symptoms",
                        0.55
                )
        );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(candidates);

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        assertEquals(
                NO_CONTEXT_ANSWER,
                response.answer()
        );

        assertTrue(response.sources().isEmpty());

        verify(semanticSearchService, times(1))
                .search(QUESTION, 10);

        verifyNoInteractions(answerGenerationService);
    }

    @Test
    void shouldAbstainForEveryStrategyWhenAcceptedPoolIsEmpty() {

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(List.of());

        for (RetrievalStrategy strategy :
                RetrievalStrategy.values()) {

            ReflectionTestUtils.setField(
                    ragService,
                    "retrievalStrategy",
                    strategy
            );

            RagAnswerResponse response =
                    ragService.answerQuestion(QUESTION);

            assertEquals(
                    NO_CONTEXT_ANSWER,
                    response.answer(),
                    "Abstention failed for strategy: " + strategy
            );

            assertTrue(response.sources().isEmpty());
        }

        verify(
                semanticSearchService,
                times(RetrievalStrategy.values().length)
        ).search(QUESTION, 10);

        verifyNoInteractions(answerGenerationService);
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
    private SemanticSearchResponse createCandidate(
            UUID documentId,
            String sectionHeading,
            double distance,
            String content) {

        return new SemanticSearchResponse(
                UUID.randomUUID(),
                documentId,
                0,
                content,
                distance,
                "sample-runbook.md",
                "Sample Runbook",
                sectionHeading
        );
    }
    @Test
    void shouldRetrieveCandidateTopKForEveryStrategy() {

        SemanticSearchResponse candidate =
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.20
                );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(List.of(candidate));

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        for (RetrievalStrategy strategy :
                RetrievalStrategy.values()) {

            ReflectionTestUtils.setField(
                    ragService,
                    "retrievalStrategy",
                    strategy
            );

            RagAnswerResponse response =
                    ragService.answerQuestion(QUESTION);

            assertEquals(
                    "Generated answer",
                    response.answer()
            );

            assertEquals(
                    1,
                    response.sources().size()
            );
        }

        verify(
                semanticSearchService,
                times(RetrievalStrategy.values().length)
        ).search(QUESTION, 10);

        verifyNoMoreInteractions(semanticSearchService);

        verify(
                answerGenerationService,
                times(RetrievalStrategy.values().length)
        ).generateAnswer(anyString());
    }
    @Test
    void shouldAcceptCandidatesAtDistanceThresholdBoundary() {

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.SEMANTIC
        );

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.3999,
                        "BELOW_THRESHOLD_CONTENT"
                ),
                createCandidate(
                        documentA,
                        "Symptoms",
                        0.40,
                        "EXACT_THRESHOLD_CONTENT"
                ),
                createCandidate(
                        documentB,
                        "Diagnosis",
                        0.4001,
                        "ABOVE_THRESHOLD_CONTENT"
                )
        );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(candidates);

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        assertEquals(2, response.sources().size());

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService)
                .generateAnswer(promptCaptor.capture());

        String prompt = promptCaptor.getValue();

        assertTrue(
                prompt.contains("BELOW_THRESHOLD_CONTENT")
        );

        assertTrue(
                prompt.contains("EXACT_THRESHOLD_CONTENT")
        );

        assertFalse(
                prompt.contains("ABOVE_THRESHOLD_CONTENT")
        );
    }
    @Test
    void shouldExcludeRejectedCandidatesFromGeneratedPrompt() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.15,
                        "Check pg_stat_replication."
                ),
                createCandidate(
                        documentA,
                        "Symptoms",
                        0.25,
                        "Monitor replication lag."
                ),
                createCandidate(
                        documentB,
                        "Resolution",
                        0.55,
                        "UNRELATED_REJECTED_CONTENT"
                )
        );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(candidates);

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Check replication status.");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService)
                .generateAnswer(promptCaptor.capture());

        String prompt = promptCaptor.getValue();

        assertTrue(
                prompt.contains("Check pg_stat_replication.")
        );

        assertTrue(
                prompt.contains("Monitor replication lag.")
        );

        assertFalse(
                prompt.contains("UNRELATED_REJECTED_CONTENT")
        );

        assertEquals(2, response.sources().size());

        assertEquals(
                "Check replication status.",
                response.answer()
        );
    }
    @Test
    void shouldIncludeOnlyFinalTopKChunksInPrompt() {

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.SEMANTIC
        );

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.10,
                        "CHUNK_ONE_CONTENT"
                ),
                createCandidate(
                        documentA,
                        "Symptoms",
                        0.15,
                        "CHUNK_TWO_CONTENT"
                ),
                createCandidate(
                        documentA,
                        "Resolution",
                        0.20,
                        "CHUNK_THREE_CONTENT"
                ),
                createCandidate(
                        documentB,
                        "Diagnosis",
                        0.25,
                        "CHUNK_FOUR_CONTENT"
                ),
                createCandidate(
                        documentB,
                        "Verification",
                        0.30,
                        "CHUNK_FIVE_CONTENT"
                )
        );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(candidates);

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService)
                .generateAnswer(promptCaptor.capture());

        String prompt = promptCaptor.getValue();

        assertEquals(3, response.sources().size());

        assertTrue(prompt.contains("CHUNK_ONE_CONTENT"));
        assertTrue(prompt.contains("CHUNK_TWO_CONTENT"));
        assertTrue(prompt.contains("CHUNK_THREE_CONTENT"));

        assertFalse(prompt.contains("CHUNK_FOUR_CONTENT"));
        assertFalse(prompt.contains("CHUNK_FIVE_CONTENT"));

        assertTrue(
                prompt.indexOf("CHUNK_ONE_CONTENT")
                        < prompt.indexOf("CHUNK_TWO_CONTENT")
        );

        assertTrue(
                prompt.indexOf("CHUNK_TWO_CONTENT")
                        < prompt.indexOf("CHUNK_THREE_CONTENT")
        );
    }
    @Test
    void shouldConstructPromptWithContextQuestionAndGroundingInstructions() {

        SemanticSearchResponse candidate =
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.15,
                        "Inspect replication lag using pg_stat_replication."
                );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(List.of(candidate));

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Inspect replication status.");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService, times(1))
                .generateAnswer(promptCaptor.capture());

        String prompt = promptCaptor.getValue();

        String normalizedPrompt =
                prompt.replaceAll("\\s+", " ").trim();

        assertTrue(
                normalizedPrompt.contains(
                        "Answer the user's question using only the provided context."
                )
        );

        assertTrue(
                normalizedPrompt.contains(
                        "Do not assume or confirm a root cause"
                )
        );

        assertTrue(
                normalizedPrompt.contains(
                        "Treat the context as reference material"
                )
        );

        assertTrue(
                prompt.contains(
                        "Inspect replication lag using pg_stat_replication."
                )
        );

        assertTrue(
                prompt.contains("Context:")
        );

        assertTrue(
                prompt.contains("Question:")
        );

        assertTrue(
                prompt.contains(QUESTION)
        );

        assertEquals(QUESTION, response.question());

        assertEquals(
                "Inspect replication status.",
                response.answer()
        );

        assertEquals(1, response.sources().size());
    }
    @Test
    void shouldChangeContextOrderingBasedOnRetrievalStrategy() {

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(
                        documentA,
                        "Symptoms",
                        0.15,
                        "SYMPTOMS_CONTENT"
                ),
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.25,
                        "DIAGNOSIS_CONTENT"
                )
        );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(candidates);

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.SEMANTIC
        );

        ragService.answerQuestion(QUESTION);

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.COMBINED
        );

        ragService.answerQuestion(QUESTION);

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService, times(2))
                .generateAnswer(promptCaptor.capture());

        List<String> prompts = promptCaptor.getAllValues();

        String semanticPrompt = prompts.get(0);
        String combinedPrompt = prompts.get(1);

        assertTrue(
                semanticPrompt.indexOf("SYMPTOMS_CONTENT")
                        < semanticPrompt.indexOf("DIAGNOSIS_CONTENT")
        );

        assertTrue(
                combinedPrompt.indexOf("DIAGNOSIS_CONTENT")
                        < combinedPrompt.indexOf("SYMPTOMS_CONTENT")
        );

        verify(semanticSearchService, times(2))
                .search(QUESTION, 10);
    }
    @Test
    void shouldExcludeGateRejectedDocumentsFromPromptAndSources() {

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.COMBINED_DOCUMENT_GATE
        );

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.10,
                        "ANCHOR_DIAGNOSIS_CONTENT"
                ),
                createCandidate(
                        documentA,
                        "Symptoms",
                        0.15,
                        "ANCHOR_SYMPTOMS_CONTENT"
                ),
                createCandidate(
                        documentB,
                        "Diagnosis",
                        0.30,
                        "GATE_REJECTED_DIAGNOSIS"
                ),
                createCandidate(
                        documentB,
                        "Resolution",
                        0.35,
                        "GATE_REJECTED_RESOLUTION"
                )
        );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(candidates);

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService, times(1))
                .generateAnswer(promptCaptor.capture());

        String prompt = promptCaptor.getValue();

        assertTrue(
                prompt.contains("ANCHOR_DIAGNOSIS_CONTENT")
        );

        assertTrue(
                prompt.contains("ANCHOR_SYMPTOMS_CONTENT")
        );

        assertFalse(
                prompt.contains("GATE_REJECTED_DIAGNOSIS")
        );

        assertFalse(
                prompt.contains("GATE_REJECTED_RESOLUTION")
        );

        assertEquals(2, response.sources().size());

        assertTrue(
                response.sources().stream()
                        .allMatch(source ->
                                documentA.equals(source.documentId())
                        )
        );
    }
    @Test
    void shouldIncludeStrongChallengerDocumentInContext() {

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.COMBINED_DOCUMENT_GATE
        );

        List<SemanticSearchResponse> candidates = List.of(
                createCandidate(
                        documentA,
                        "Diagnosis",
                        0.15,
                        "ANCHOR_DOCUMENT_CONTENT"
                ),
                createCandidate(
                        documentA,
                        "Symptoms",
                        0.20,
                        "ANCHOR_ADDITIONAL_CONTENT"
                ),
                createCandidate(
                        documentB,
                        "Diagnosis",
                        0.18,
                        "CHALLENGER_DOCUMENT_CONTENT"
                )
        );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(candidates);

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService)
                .generateAnswer(promptCaptor.capture());

        String prompt = promptCaptor.getValue();

        assertTrue(
                prompt.contains("ANCHOR_DOCUMENT_CONTENT")
        );

        assertTrue(
                prompt.contains("CHALLENGER_DOCUMENT_CONTENT")
        );

        assertEquals(3, response.sources().size());

        assertEquals(
                2L,
                response.sources().stream()
                        .map(RagSourceResponse::documentId)
                        .distinct()
                        .count()
        );
    }
    @Test
    void shouldPreserveOriginalChunkMetadataInResponseSources() {

        SemanticSearchResponse candidate =
                new SemanticSearchResponse(
                        UUID.randomUUID(),
                        documentA,
                        4,
                        "Inspect replication status.",
                        0.18,
                        "03-postgres-replication-lag.md",
                        "PostgreSQL Replication Lag",
                        "Diagnosis"
                );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(List.of(candidate));

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        assertEquals(1, response.sources().size());

        RagSourceResponse source =
                response.sources().getFirst();

        assertEquals(
                candidate.documentId(),
                source.documentId()
        );

        assertEquals(
                candidate.chunkIndex(),
                source.chunkIndex()
        );

        assertEquals(
                candidate.distance(),
                source.distance(),
                0.000001
        );

        assertEquals(
                candidate.filename(),
                source.filename()
        );

        assertEquals(
                candidate.documentTitle(),
                source.documentTitle()
        );

        assertEquals(
                candidate.sectionHeading(),
                source.sectionHeading()
        );
    }
    @Test
    void shouldPreserveIdenticalSelectionOrderInPromptAndSources() {

        ReflectionTestUtils.setField(
                ragService,
                "retrievalStrategy",
                RetrievalStrategy.COMBINED
        );

        SemanticSearchResponse symptoms =
                new SemanticSearchResponse(
                        UUID.randomUUID(),
                        documentA,
                        1,
                        "SYMPTOMS_CONTEXT",
                        0.15,
                        "postgres-runbook.md",
                        "PostgreSQL Runbook",
                        "Symptoms"
                );

        SemanticSearchResponse diagnosis =
                new SemanticSearchResponse(
                        UUID.randomUUID(),
                        documentA,
                        3,
                        "DIAGNOSIS_CONTEXT",
                        0.25,
                        "postgres-runbook.md",
                        "PostgreSQL Runbook",
                        "Diagnosis"
                );

        SemanticSearchResponse verification =
                new SemanticSearchResponse(
                        UUID.randomUUID(),
                        documentA,
                        5,
                        "VERIFICATION_CONTEXT",
                        0.35,
                        "postgres-runbook.md",
                        "PostgreSQL Runbook",
                        "Verification"
                );

        when(semanticSearchService.search(QUESTION, 10))
                .thenReturn(
                        List.of(symptoms, diagnosis, verification)
                );

        when(answerGenerationService.generateAnswer(anyString()))
                .thenReturn("Generated answer");

        RagAnswerResponse response =
                ragService.answerQuestion(QUESTION);

        ArgumentCaptor<String> promptCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(answerGenerationService)
                .generateAnswer(promptCaptor.capture());

        String prompt = promptCaptor.getValue();

        assertEquals(3, response.sources().size());

        assertTrue(prompt.contains("DIAGNOSIS_CONTEXT"));
        assertTrue(prompt.contains("SYMPTOMS_CONTEXT"));
        assertTrue(prompt.contains("VERIFICATION_CONTEXT"));

        assertTrue(
                prompt.indexOf("DIAGNOSIS_CONTEXT")
                        < prompt.indexOf("SYMPTOMS_CONTEXT")
        );

        assertTrue(
                prompt.indexOf("SYMPTOMS_CONTEXT")
                        < prompt.indexOf("VERIFICATION_CONTEXT")
        );

        List<Integer> sourceChunkIndexes =
                response.sources().stream()
                        .map(RagSourceResponse::chunkIndex)
                        .toList();

        assertEquals(
                List.of(3, 1, 5),
                sourceChunkIndexes
        );
    }
}