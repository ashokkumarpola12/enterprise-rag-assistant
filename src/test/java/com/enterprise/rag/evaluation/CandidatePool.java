package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.retrieval.*;
import java.util.*;
public record CandidatePool(List<SemanticSearchResponse> rawRetrievedChunks,
                            List<SemanticSearchResponse> acceptedCandidates) {
    public CandidatePool {
        rawRetrievedChunks = List.copyOf(rawRetrievedChunks);
        acceptedCandidates = List.copyOf(acceptedCandidates);
        if (new HashSet<>(rawRetrievedChunks).size() != rawRetrievedChunks.size()
                || new HashSet<>(acceptedCandidates).size() != acceptedCandidates.size()
                || !rawRetrievedChunks.containsAll(acceptedCandidates)) {
            throw new IllegalArgumentException("Invalid candidate pool");
        }
    }
    public int rawRetrievedCount() { return rawRetrievedChunks.size(); }
    public int acceptedCount() { return acceptedCandidates.size(); }
    public int distanceFilteredCount() { return rawRetrievedCount() - acceptedCount(); }
    public boolean isEmpty() { return acceptedCandidates.isEmpty(); }
}
