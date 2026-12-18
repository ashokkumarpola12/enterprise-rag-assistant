
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;

import java.util.List;

public record RetrievalSelection(

        List<SemanticSearchResponse> rawRetrievedChunks,
        List<SemanticSearchResponse> selectedChunks

) {

    public RetrievalSelection {

        rawRetrievedChunks = List.copyOf(rawRetrievedChunks);

        selectedChunks = List.copyOf(selectedChunks);
    }

    public int rawRetrievedCount() {
        return rawRetrievedChunks.size();
    }

    public int selectedChunkCount() {
        return selectedChunks.size();
    }

    public int filteredChunkCount() {
        return rawRetrievedCount() - selectedChunkCount();
    }

    public boolean rejected() {
        return selectedChunks.isEmpty();
    }
}
