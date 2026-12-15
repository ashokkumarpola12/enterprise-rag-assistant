
package com.enterprise.rag.retrieval;

import com.enterprise.rag.dto.SemanticSearchResponse;

public record RankedChunk(
        SemanticSearchResponse chunk,
        double semanticSimilarity,
        double documentBoost,
        double sectionBoost,
        double finalScore
) {
}
