
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;

import java.util.List;

public final class EvaluationSectionMapper {

    private EvaluationSectionMapper() {
    }

    public static List<DocumentSectionKey> toExpectedRelevantSections(
            List<ExpectedDocument> expectedDocuments
    ) {
        return expectedDocuments.stream()
                .flatMap(document ->
                        document.relevantSections().stream()
                                .map(section -> new DocumentSectionKey(
                                        document.filename(),
                                        section
                                ))
                )
                .distinct()
                .toList();
    }

    public static List<DocumentSectionKey> toExpectedPrimarySections(
            List<ExpectedDocument> expectedDocuments
    ) {
        return expectedDocuments.stream()
                .map(document -> new DocumentSectionKey(
                        document.filename(),
                        document.primarySection()
                ))
                .distinct()
                .toList();
    }

    public static List<DocumentSectionKey> toRetrievedSections(
            List<SemanticSearchResponse> retrievedChunks
    ) {
        return retrievedChunks.stream()
                .map(chunk -> new DocumentSectionKey(
                        chunk.filename(),
                        chunk.sectionHeading()
                ))
                .toList();
    }
}
