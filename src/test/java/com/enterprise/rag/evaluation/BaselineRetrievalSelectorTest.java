package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.service.SemanticSearchService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BaselineRetrievalSelectorTest {

    private static final String QUESTION =
            "How do I diagnose PostgreSQL replication lag?";

    private static final String POSTGRES =
            "03-postgres-replication-lag.md";

    private static final int TOP_K = 3;

    private static final double MAX_DISTANCE = 0.40;

    private SemanticSearchService semanticSearchService;

    private BaselineRetrievalSelector selector;

    @BeforeEach
    void setUp() {

        semanticSearchService =
                mock(SemanticSearchService.class);

        selector = new BaselineRetrievalSelector(
                semanticSearchService
        );
    }

    private SemanticSearchResponse createChunk(
            UUID documentId,
            String sectionHeading,
            int chunkIndex,
            double distance
    ) {

        return new SemanticSearchResponse(
                UUID.randomUUID(),
                documentId,
                chunkIndex,
                "Sample chunk content",
                distance,
                POSTGRES,
                "PostgreSQL Replication Lag",
                sectionHeading
        );
    }


    @Test
    void shouldSelectAllChunksBelowThreshold() {

        UUID documentId = UUID.randomUUID();

        List<SemanticSearchResponse> chunks = List.of(
                createChunk(documentId, "Symptoms", 1, 0.15),
                createChunk(documentId, "Diagnosis", 3, 0.25),
                createChunk(documentId, "Resolution", 4, 0.35)
        );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(chunks);

        RetrievalSelection result =
                selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        assertEquals(chunks, result.rawRetrievedChunks());
        assertEquals(chunks, result.selectedChunks());

        assertEquals(3, result.rawRetrievedCount());
        assertEquals(3, result.selectedChunkCount());
        assertEquals(0, result.filteredChunkCount());

        assertFalse(result.rejected());
    }

    @Test
    void shouldFilterChunksAboveThreshold() {

        UUID documentId = UUID.randomUUID();

        SemanticSearchResponse first =
                createChunk(documentId, "Symptoms", 1, 0.20);

        SemanticSearchResponse second =
                createChunk(documentId, "Diagnosis", 3, 0.35);

        SemanticSearchResponse third =
                createChunk(documentId, "Resolution", 4, 0.45);

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of(first, second, third));

        RetrievalSelection result =
                selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        assertEquals(
                List.of(first, second, third),
                result.rawRetrievedChunks()
        );

        assertEquals(
                List.of(first, second),
                result.selectedChunks()
        );

        assertEquals(3, result.rawRetrievedCount());
        assertEquals(2, result.selectedChunkCount());
        assertEquals(1, result.filteredChunkCount());

        assertFalse(result.rejected());
    }

    @Test
    void shouldIncludeChunkExactlyAtThreshold() {

        SemanticSearchResponse chunk = createChunk(
                UUID.randomUUID(),
                "Diagnosis",
                3,
                0.40
        );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of(chunk));

        RetrievalSelection result =
                selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        assertEquals(List.of(chunk), result.selectedChunks());
        assertFalse(result.rejected());
    }

    @Test
    void shouldRejectWhenAllChunksExceedThreshold() {

        UUID documentId = UUID.randomUUID();

        List<SemanticSearchResponse> chunks = List.of(
                createChunk(documentId, "Symptoms", 1, 0.45),
                createChunk(documentId, "Diagnosis", 3, 0.50),
                createChunk(documentId, "Resolution", 4, 0.60)
        );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(chunks);

        RetrievalSelection result =
                selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        assertEquals(3, result.rawRetrievedCount());
        assertEquals(0, result.selectedChunkCount());
        assertEquals(3, result.filteredChunkCount());

        assertTrue(result.rejected());
    }

    @Test
    void shouldRejectWhenSearchReturnsNoChunks() {

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of());

        RetrievalSelection result =
                selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        assertTrue(result.rawRetrievedChunks().isEmpty());
        assertTrue(result.selectedChunks().isEmpty());

        assertEquals(0, result.filteredChunkCount());
        assertTrue(result.rejected());
    }

    @Test
    void shouldPreserveOriginalRetrievalOrder() {

        UUID documentId = UUID.randomUUID();

        SemanticSearchResponse first =
                createChunk(documentId, "Symptoms", 1, 0.15);

        SemanticSearchResponse second =
                createChunk(documentId, "Diagnosis", 3, 0.25);

        SemanticSearchResponse third =
                createChunk(documentId, "Likely causes", 2, 0.25);

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of(first, second, third));

        RetrievalSelection result =
                selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        assertEquals(
                List.of(first, second, third),
                result.selectedChunks()
        );
    }

    @Test
    void shouldPreserveDistinctChunksFromSameSection() {

        UUID documentId = UUID.randomUUID();

        SemanticSearchResponse first =
                createChunk(documentId, "Resolution", 4, 0.20);

        SemanticSearchResponse second =
                createChunk(documentId, "Resolution", 5, 0.25);

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of(first, second));

        RetrievalSelection result =
                selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        assertNotEquals(first.id(), second.id());

        assertEquals(
                List.of(first, second),
                result.selectedChunks()
        );

        assertEquals(2, result.selectedChunkCount());
    }

    @Test
    void shouldInvokeSemanticSearchExactlyOnce() {

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of());

        selector.select(QUESTION, TOP_K, MAX_DISTANCE);

        verify(semanticSearchService, times(1))
                .search(QUESTION, TOP_K);

        verifyNoMoreInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectInvalidQuestion() {

        assertThrows(
                IllegalArgumentException.class,
                () -> selector.select(null, TOP_K, MAX_DISTANCE)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> selector.select("", TOP_K, MAX_DISTANCE)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> selector.select("   ", TOP_K, MAX_DISTANCE)
        );

        verifyNoInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectInvalidTopK() {

        assertThrows(
                IllegalArgumentException.class,
                () -> selector.select(QUESTION, 0, MAX_DISTANCE)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> selector.select(QUESTION, -1, MAX_DISTANCE)
        );

        verifyNoInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectInvalidMaximumDistance() {

        double[] invalidDistances = {
                -0.10,
                2.10,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY
        };

        for (double distance : invalidDistances) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> selector.select(
                            QUESTION,
                            TOP_K,
                            distance
                    )
            );
        }

        verifyNoInteractions(semanticSearchService);
    }

    @Test
    void shouldRejectNullSearchResponse() {

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> selector.select(
                        QUESTION, TOP_K, MAX_DISTANCE
                )
        );
    }

    @Test
    void shouldRejectMoreResultsThanTopK() {

        UUID documentId = UUID.randomUUID();

        List<SemanticSearchResponse> chunks = List.of(
                createChunk(documentId, "Symptoms", 1, 0.10),
                createChunk(documentId, "Likely causes", 2, 0.20),
                createChunk(documentId, "Diagnosis", 3, 0.30),
                createChunk(documentId, "Resolution", 4, 0.35)
        );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(chunks);

        assertThrows(
                IllegalStateException.class,
                () -> selector.select(
                        QUESTION, TOP_K, MAX_DISTANCE
                )
        );
    }

    @Test
    void shouldRejectDuplicatePhysicalChunkIds() {

        SemanticSearchResponse chunk = createChunk(
                UUID.randomUUID(),
                "Diagnosis",
                3,
                0.25
        );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of(chunk, chunk));

        assertThrows(
                IllegalStateException.class,
                () -> selector.select(
                        QUESTION, TOP_K, MAX_DISTANCE
                )
        );
    }

    @Test
    void shouldRejectNullChunkOrChunkId() {

        SemanticSearchResponse validChunk = createChunk(
                UUID.randomUUID(),
                "Diagnosis",
                3,
                0.25
        );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(Arrays.asList(validChunk, null));

        assertThrows(
                IllegalStateException.class,
                () -> selector.select(
                        QUESTION, TOP_K, MAX_DISTANCE
                )
        );

        SemanticSearchResponse invalidChunk =
                new SemanticSearchResponse(
                        null,
                        UUID.randomUUID(),
                        3,
                        "Sample content",
                        0.25,
                        POSTGRES,
                        "PostgreSQL Replication Lag",
                        "Diagnosis"
                );

        when(semanticSearchService.search(QUESTION, TOP_K))
                .thenReturn(List.of(invalidChunk));

        assertThrows(
                IllegalStateException.class,
                () -> selector.select(
                        QUESTION, TOP_K, MAX_DISTANCE
                )
        );
    }

    @Test
    void shouldRejectNonFiniteCosineDistance() {

        double[] invalidDistances = {
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY
        };

        for (double distance : invalidDistances) {

            SemanticSearchResponse chunk = createChunk(
                    UUID.randomUUID(),
                    "Diagnosis",
                    3,
                    distance
            );

            when(semanticSearchService.search(QUESTION, TOP_K))
                    .thenReturn(List.of(chunk));

            assertThrows(
                    IllegalStateException.class,
                    () -> selector.select(
                            QUESTION, TOP_K, MAX_DISTANCE
                    )
            );
        }
    }




    @Test
    void shouldRetainExpandedPoolWithoutFinalTruncation() {
        UUID document = UUID.randomUUID();
        var chunks = java.util.stream.IntStream.range(0, 10)
                .mapToObj(i -> createChunk(document, "Diagnosis", i, i < 7 ? 0.40 : 0.45))
                .toList();
        when(semanticSearchService.search(QUESTION, 10)).thenReturn(chunks);
        var pool = selector.retrieve(QUESTION, 10, MAX_DISTANCE);
        assertEquals(10, pool.rawRetrievedCount());
        assertEquals(chunks.subList(0, 7), pool.acceptedCandidates());
        assertEquals(3, pool.distanceFilteredCount());
        assertThrows(UnsupportedOperationException.class, () -> pool.acceptedCandidates().clear());
        verify(semanticSearchService).search(QUESTION, 10);
        verifyNoMoreInteractions(semanticSearchService);
    }
}
