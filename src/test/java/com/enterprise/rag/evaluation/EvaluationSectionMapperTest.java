
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EvaluationSectionMapperTest {

    private static final String PAYMENTS =
            "01-payments-high-latency.md";

    private static final String POSTGRES =
            "03-postgres-replication-lag.md";

    private static final String AKS =
            "04-aks-crashloopbackoff.md";


    @Test
    void shouldMapRelevantSectionsFromSingleDocument() {

        ExpectedDocument document = new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of("Diagnosis", "Symptoms")
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedRelevantSections(
                        List.of(document)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis"),
                        new DocumentSectionKey(PAYMENTS, "Symptoms")
                ),
                result
        );
    }

    @Test
    void shouldFlattenRelevantSectionsAcrossDocuments() {

        ExpectedDocument payments = new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of("Diagnosis", "Symptoms")
        );

        ExpectedDocument postgres = new ExpectedDocument(
                POSTGRES,
                "Diagnosis",
                List.of("Diagnosis", "Likely causes")
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedRelevantSections(
                        List.of(payments, postgres)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis"),
                        new DocumentSectionKey(PAYMENTS, "Symptoms"),
                        new DocumentSectionKey(POSTGRES, "Diagnosis"),
                        new DocumentSectionKey(POSTGRES, "Likely causes")
                ),
                result
        );
    }

    @Test
    void shouldDeduplicateExpectedRelevantSections() {

        ExpectedDocument document = new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of("Diagnosis", "Diagnosis", "Symptoms")
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedRelevantSections(
                        List.of(document)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis"),
                        new DocumentSectionKey(PAYMENTS, "Symptoms")
                ),
                result
        );
    }

    @Test
    void shouldPreserveSameSectionFromDifferentDocuments() {

        ExpectedDocument payments = new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of("Diagnosis")
        );

        ExpectedDocument postgres = new ExpectedDocument(
                POSTGRES,
                "Diagnosis",
                List.of("Diagnosis")
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedRelevantSections(
                        List.of(payments, postgres)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis"),
                        new DocumentSectionKey(POSTGRES, "Diagnosis")
                ),
                result
        );
    }

    @Test
    void shouldReturnEmptyRelevantSectionsForEmptyDocuments() {

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedRelevantSections(
                        List.of()
                );

        assertTrue(result.isEmpty());
    }


    @Test
    void shouldMapPrimarySectionFromSingleDocument() {

        ExpectedDocument document = new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of("Diagnosis", "Symptoms", "Likely causes")
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedPrimarySections(
                        List.of(document)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis")
                ),
                result
        );
    }

    @Test
    void shouldMapPrimarySectionsAcrossDocuments() {

        ExpectedDocument payments = new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of("Diagnosis", "Symptoms")
        );

        ExpectedDocument postgres = new ExpectedDocument(
                POSTGRES,
                "Resolution",
                List.of("Diagnosis", "Resolution")
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedPrimarySections(
                        List.of(payments, postgres)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis"),
                        new DocumentSectionKey(POSTGRES, "Resolution")
                ),
                result
        );
    }

    @Test
    void shouldDeduplicateExpectedPrimarySections() {

        ExpectedDocument document = new ExpectedDocument(
                PAYMENTS,
                "Diagnosis",
                List.of("Diagnosis")
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedPrimarySections(
                        List.of(document, document)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Diagnosis")
                ),
                result
        );
    }

    @Test
    void shouldReturnEmptyPrimarySectionsForEmptyDocuments() {

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toExpectedPrimarySections(
                        List.of()
                );

        assertTrue(result.isEmpty());
    }


    private SemanticSearchResponse createChunk(
            UUID documentId,
            String filename,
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
                filename,
                "Sample document title",
                sectionHeading
        );
    }


    @Test
    void shouldPreserveRetrievedSectionOrder() {

        UUID paymentsId = UUID.randomUUID();
        UUID postgresId = UUID.randomUUID();

        SemanticSearchResponse first = createChunk(
                paymentsId, PAYMENTS, "Symptoms", 1, 0.20
        );

        SemanticSearchResponse second = createChunk(
                postgresId, POSTGRES, "Diagnosis", 3, 0.25
        );

        SemanticSearchResponse third = createChunk(
                paymentsId, PAYMENTS, "Diagnosis", 3, 0.30
        );

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toRetrievedSections(
                        List.of(first, second, third)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(PAYMENTS, "Symptoms"),
                        new DocumentSectionKey(POSTGRES, "Diagnosis"),
                        new DocumentSectionKey(PAYMENTS, "Diagnosis")
                ),
                result
        );
    }

    @Test
    void shouldPreserveMultiplePhysicalChunksFromSameSection() {

        UUID aksId = UUID.randomUUID();

        SemanticSearchResponse first = createChunk(
                aksId, AKS, "Resolution", 4, 0.25
        );

        SemanticSearchResponse second = createChunk(
                aksId, AKS, "Resolution", 5, 0.28
        );

        SemanticSearchResponse third = createChunk(
                aksId, AKS, "Diagnosis", 3, 0.30
        );

        assertNotEquals(first.id(), second.id());

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toRetrievedSections(
                        List.of(first, second, third)
                );

        assertEquals(
                List.of(
                        new DocumentSectionKey(AKS, "Resolution"),
                        new DocumentSectionKey(AKS, "Resolution"),
                        new DocumentSectionKey(AKS, "Diagnosis")
                ),
                result
        );

        assertEquals(3, result.size());
    }

    @Test
    void shouldReturnEmptyRetrievedSectionsForEmptyChunks() {

        List<DocumentSectionKey> result =
                EvaluationSectionMapper.toRetrievedSections(
                        List.of()
                );

        assertTrue(result.isEmpty());
    }



}
