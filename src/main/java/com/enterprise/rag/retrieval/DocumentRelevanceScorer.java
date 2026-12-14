
package com.enterprise.rag.retrieval;

import com.enterprise.rag.dto.SemanticSearchResponse;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class DocumentRelevanceScorer {

    private static final double DOCUMENT_WEIGHT = 0.30;

    public Map<UUID, Double> score(
            List<SemanticSearchResponse> candidates) {

        if (candidates == null || candidates.isEmpty()) {
            return Map.of();
        }

        Map<UUID, Double> minimumDistances = new HashMap<>();

        for (SemanticSearchResponse candidate : candidates) {

            if (candidate == null
                    || candidate.documentId() == null
                    || !Double.isFinite(candidate.distance())) {
                continue;
            }

            minimumDistances.merge(
                    candidate.documentId(),
                    candidate.distance(),
                    Math::min
            );
        }

        Map<UUID, Double> documentScores = new HashMap<>();

        minimumDistances.forEach((documentId, distance) -> {

            double similarity = Math.max(0.0, 1.0 - distance);

            double documentBoost =
                    DOCUMENT_WEIGHT * similarity;

            documentScores.put(documentId, documentBoost);
        });

        return documentScores;
    }
}
