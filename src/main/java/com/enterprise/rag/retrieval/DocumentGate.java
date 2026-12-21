package com.enterprise.rag.retrieval;

import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class DocumentGate {

    private static final double EPSILON = 1e-9;

    public enum DecisionReason {
        ANCHOR,
        CHALLENGER,
        RESCUE,
        INSUFFICIENT_EVIDENCE,
        DOCUMENT_LIMIT_REACHED
    }

    public record DocumentDecision(
            UUID documentId,
            double minimumDistance,
            double distanceGap,
            double bestFinalScore,
            boolean admitted,
            DecisionReason reason
    ) {
    }

    public record GateResult(
            List<RankedChunk> eligibleChunks,
            Set<UUID> admittedDocuments,
            List<DocumentDecision> decisions
    ) {

        public GateResult {
            eligibleChunks = List.copyOf(eligibleChunks);
            admittedDocuments = Set.copyOf(admittedDocuments);
            decisions = List.copyOf(decisions);
        }
    }

    private record DocumentEvidence(
            UUID documentId,
            List<RankedChunk> chunks,
            double minimumDistance,
            double bestFinalScore
    ) {
    }

    private record EligibleDocument(
            DocumentEvidence evidence,
            DecisionReason reason,
            double qualifyingScore
    ) {
    }

    public GateResult apply(
            List<RankedChunk> rankedCandidates,
            RetrievalConfig.GateConfig config) {

        Objects.requireNonNull(
                rankedCandidates,
                "Ranked candidates must not be null"
        );

        Objects.requireNonNull(
                config,
                "Gate configuration must not be null"
        );

        if (rankedCandidates.isEmpty()) {
            return new GateResult(
                    List.of(),
                    Set.of(),
                    List.of()
            );
        }

        // Step 1: Group chunks by document.

        Map<UUID, List<RankedChunk>> grouped =
                new HashMap<>();

        for (RankedChunk ranked : rankedCandidates) {

            grouped.computeIfAbsent(
                    ranked.chunk().documentId(),
                    id -> new ArrayList<>()
            ).add(ranked);
        }

        // Step 2: Build document-level evidence.

        List<DocumentEvidence> documents =
                grouped.entrySet().stream()
                        .map(entry -> new DocumentEvidence(
                                entry.getKey(),
                                List.copyOf(entry.getValue()),
                                entry.getValue().stream()
                                        .mapToDouble(
                                                ranked -> ranked.chunk().distance()
                                        )
                                        .min()
                                        .orElseThrow(),
                                entry.getValue().stream()
                                        .mapToDouble(RankedChunk::finalScore)
                                        .max()
                                        .orElseThrow()
                        ))
                        .sorted(
                                Comparator.comparingDouble(
                                        DocumentEvidence::minimumDistance
                                ).thenComparing(
                                        DocumentEvidence::documentId
                                )
                        )
                        .toList();

        // Step 3: Select the anchor document.

        DocumentEvidence anchor = documents.getFirst();

        Set<UUID> admittedDocuments =
                new LinkedHashSet<>();

        admittedDocuments.add(anchor.documentId());

        List<DocumentDecision> decisions =
                new ArrayList<>();

        decisions.add(createDecision(
                anchor,
                anchor,
                true,
                DecisionReason.ANCHOR
        ));

        List<EligibleDocument> eligibleChallengers =
                new ArrayList<>();

        // Step 4: Evaluate remaining documents.

        for (DocumentEvidence document : documents) {

            if (document.documentId()
                    .equals(anchor.documentId())) {
                continue;
            }

            double distanceGap =
                    document.minimumDistance()
                            - anchor.minimumDistance();

            // Normal challenger admission.

            if (distanceGap
                    <= config.challengerMaxDistanceGap()
                    + EPSILON) {

                eligibleChallengers.add(
                        new EligibleDocument(
                                document,
                                DecisionReason.CHALLENGER,
                                document.bestFinalScore()
                        )
                );

                continue;
            }

            // Rescue admission.

            OptionalDouble rescueScore =
                    findRescueScore(
                            document,
                            anchor,
                            config
                    );

            if (rescueScore.isPresent()) {

                eligibleChallengers.add(
                        new EligibleDocument(
                                document,
                                DecisionReason.RESCUE,
                                rescueScore.getAsDouble()
                        )
                );

            } else {

                decisions.add(createDecision(
                        document,
                        anchor,
                        false,
                        DecisionReason.INSUFFICIENT_EVIDENCE
                ));
            }
        }

        // Step 5: Rank eligible challenger documents.

        eligibleChallengers.sort(
                Comparator
                        .comparingInt(
                                (EligibleDocument candidate) ->
                                        candidate.reason()
                                                == DecisionReason.CHALLENGER
                                                ? 0 : 1
                        )
                        .thenComparing(
                                Comparator.comparingDouble(
                                        EligibleDocument::qualifyingScore
                                ).reversed()
                        )
                        .thenComparingDouble(
                                candidate ->
                                        candidate.evidence()
                                                .minimumDistance()
                        )
                        .thenComparing(
                                candidate ->
                                        candidate.evidence()
                                                .documentId()
                        )
        );

        // Step 6: Enforce the document limit.

        for (EligibleDocument candidate :
                eligibleChallengers) {

            DocumentEvidence document =
                    candidate.evidence();

            if (admittedDocuments.size()
                    < config.maxDocuments()) {

                admittedDocuments.add(
                        document.documentId()
                );

                decisions.add(createDecision(
                        document,
                        anchor,
                        true,
                        candidate.reason()
                ));

            } else {

                decisions.add(createDecision(
                        document,
                        anchor,
                        false,
                        DecisionReason.DOCUMENT_LIMIT_REACHED
                ));
            }
        }

        // Step 7: Preserve the existing chunk ranking.
        // No backfill from rejected documents.

        List<RankedChunk> eligibleChunks =
                rankedCandidates.stream()
                        .filter(ranked ->
                                admittedDocuments.contains(
                                        ranked.chunk().documentId()
                                )
                        )
                        .toList();

        return new GateResult(
                eligibleChunks,
                admittedDocuments,
                decisions
        );
    }

    private OptionalDouble findRescueScore(
            DocumentEvidence document,
            DocumentEvidence anchor,
            RetrievalConfig.GateConfig config) {

        return document.chunks().stream()

                .filter(ranked ->
                        ranked.chunk().distance()
                                - anchor.minimumDistance()
                                <= config.rescueMaxDistanceGap()
                                + EPSILON
                )

                .filter(ranked ->
                        ranked.sectionBoost()
                                + EPSILON
                                >= config.rescueMinSectionBoost()
                )

                .filter(ranked ->
                        anchor.bestFinalScore()
                                - ranked.finalScore()
                                <= config.rescueMaxFinalScoreGap()
                                + EPSILON
                )

                .mapToDouble(RankedChunk::finalScore)
                .max();
    }

    private DocumentDecision createDecision(
            DocumentEvidence document,
            DocumentEvidence anchor,
            boolean admitted,
            DecisionReason reason) {

        return new DocumentDecision(
                document.documentId(),
                document.minimumDistance(),
                document.minimumDistance()
                        - anchor.minimumDistance(),
                document.bestFinalScore(),
                admitted,
                reason
        );
    }
}