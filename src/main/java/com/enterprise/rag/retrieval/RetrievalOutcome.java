package com.enterprise.rag.retrieval;

import com.enterprise.rag.dto.SemanticSearchResponse;

import java.util.List;
import java.util.Objects;

public record RetrievalOutcome(

        RetrievalConfig config,

        QuestionIntent intent,

        List<SemanticSearchResponse> acceptedCandidates,

        List<RankedChunk> rankedCandidates,

        List<RankedChunk> selectedChunks,

        List<DocumentGate.DocumentDecision> gateDecisions

) {

    public RetrievalOutcome {

        Objects.requireNonNull(
                config,
                "Retrieval configuration must not be null"
        );

        Objects.requireNonNull(
                intent,
                "Question intent must not be null"
        );

        acceptedCandidates = List.copyOf(acceptedCandidates);

        rankedCandidates = List.copyOf(rankedCandidates);

        selectedChunks = List.copyOf(selectedChunks);

        gateDecisions = List.copyOf(gateDecisions);

        if (selectedChunks.size() > config.finalK()) {

            throw new IllegalArgumentException(
                    "Selected chunks must not exceed final K"
            );
        }
    }

    public RetrievalStrategy strategy() {

        return config.strategy();
    }

    public int acceptedCount() {

        return acceptedCandidates.size();
    }

    public int rankedCount() {

        return rankedCandidates.size();
    }

    public int selectedCount() {

        return selectedChunks.size();
    }

    public boolean gateApplied() {

        return strategy()
                == RetrievalStrategy.COMBINED_DOCUMENT_GATE;
    }

    public boolean hasSelectedChunks() {

        return !selectedChunks.isEmpty();
    }
}