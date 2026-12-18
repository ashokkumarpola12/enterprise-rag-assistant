
package com.enterprise.rag.evaluation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RetrievalMetrics {

    public static <T> double precisionAtK(
            List<T> retrievedItems,
            List<T> expectedRelevantItems,
            int k
    ) {
        if (k <= 0) {
            throw new IllegalArgumentException(
                    "K must be greater than zero"
            );
        }

        Set<T> relevant =
                new HashSet<>(expectedRelevantItems);

        long relevantRetrieved = retrievedItems.stream()
                .limit(k)
                .filter(relevant::contains)
                .count();

        return (double) relevantRetrieved / k;
    }

    public static <T> double recallAtK(
            List<T> retrievedItems,
            List<T> expectedRelevantItems,
            int k
    ) {
        if (k <= 0) {
            throw new IllegalArgumentException(
                    "K must be greater than zero"
            );
        }

        Set<T> relevant =
                new HashSet<>(expectedRelevantItems);

        if (relevant.isEmpty()) {
            return 0.0;
        }

        long relevantRetrieved = retrievedItems.stream()
                .limit(k)
                .filter(relevant::contains)
                .distinct()
                .count();

        return (double) relevantRetrieved / relevant.size();
    }

    public static <T> double reciprocalRankAtK(
            List<T> retrievedItems,
            List<T> expectedPrimaryItems,
            int k
    ) {
        if (k <= 0) {
            throw new IllegalArgumentException(
                    "K must be greater than zero"
            );
        }

        Set<T> primaryItems =
                new HashSet<>(expectedPrimaryItems);

        if (primaryItems.isEmpty()) {
            return 0.0;
        }

        int limit = Math.min(k, retrievedItems.size());

        for (int i = 0; i < limit; i++) {

            if (primaryItems.contains(retrievedItems.get(i))) {

                return 1.0 / (i + 1);
            }
        }

        return 0.0;
    }


    public static <T> double primarySectionAccuracyAt1(
            List<T> retrievedItems,
            List<T> expectedPrimaryItems
    ) {
        return reciprocalRankAtK(
                retrievedItems,
                expectedPrimaryItems,
                1
        );
    }

    public static double documentCoverageAtK(
            List<DocumentSectionKey> retrievedSections,
            List<DocumentSectionKey> expectedSections,
            int k
    ) {
        List<String> retrievedDocuments = retrievedSections.stream()
                .map(DocumentSectionKey::filename)
                .toList();

        List<String> expectedDocuments = expectedSections.stream()
                .map(DocumentSectionKey::filename)
                .toList();

        return recallAtK(
                retrievedDocuments,
                expectedDocuments,
                k
        );
    }

    public static double primarySectionCoverageAtK(
            List<DocumentSectionKey> retrievedSections,
            List<DocumentSectionKey> expectedPrimarySections,
            int k
    ) {
        return recallAtK(
                retrievedSections,
                expectedPrimarySections,
                k
        );
    }


    private static <T> double contaminationRatioAtK(
            List<T> retrievedItems,
            List<T> expectedRelevantItems,
            int k
    ) {
        if (k <= 0) {
            throw new IllegalArgumentException(
                    "K must be greater than zero"
            );
        }

        int actualResultCount = Math.min(
                k,
                retrievedItems.size()
        );

        if (actualResultCount == 0) {
            return 0.0;
        }

        Set<T> relevantItems =
                new HashSet<>(expectedRelevantItems);

        long contaminatedCount = retrievedItems.stream()
                .limit(k)
                .filter(item -> !relevantItems.contains(item))
                .count();

        return (double) contaminatedCount / actualResultCount;
    }

    public static double documentContaminationRatioAtK(
            List<DocumentSectionKey> retrievedSections,
            List<DocumentSectionKey> expectedSections,
            int k
    ) {
        List<String> retrievedDocuments = retrievedSections.stream()
                .map(DocumentSectionKey::filename)
                .toList();

        List<String> expectedDocuments = expectedSections.stream()
                .map(DocumentSectionKey::filename)
                .toList();

        return contaminationRatioAtK(
                retrievedDocuments,
                expectedDocuments,
                k
        );
    }

    public static double sectionContaminationRatioAtK(
            List<DocumentSectionKey> retrievedSections,
            List<DocumentSectionKey> expectedRelevantSections,
            int k
    ) {
        return contaminationRatioAtK(
                retrievedSections,
                expectedRelevantSections,
                k
        );
    }

    public static boolean hasDocumentContaminationAtK(
            List<DocumentSectionKey> retrievedSections,
            List<DocumentSectionKey> expectedSections,
            int k
    ) {
        return documentContaminationRatioAtK(
                retrievedSections,
                expectedSections,
                k
        ) > 0.0;
    }


    public static RejectionOutcome classifyRejection(
            Answerability answerability,
            List<?> selectedChunks
    ) {
        if (answerability == null) {
            throw new IllegalArgumentException(
                    "Answerability must not be null"
            );
        }

        if (selectedChunks == null) {
            throw new IllegalArgumentException(
                    "Selected chunks must not be null"
            );
        }

        boolean expectedRejection =
                answerability == Answerability.UNANSWERABLE;

        boolean actualRejection = selectedChunks.isEmpty();

        if (expectedRejection) {

            return actualRejection
                    ? RejectionOutcome.CORRECT_REJECTION
                    : RejectionOutcome.FALSE_ACCEPTANCE;
        }

        return actualRejection
                ? RejectionOutcome.FALSE_REJECTION
                : RejectionOutcome.CORRECT_ACCEPTANCE;
    }

    public static double correctRejectionRate(
            List<RejectionOutcome> outcomes
    ) {
        return rejectionOutcomeRate(
                outcomes,
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.FALSE_ACCEPTANCE
        );
    }

    public static double falseRejectionRate(
            List<RejectionOutcome> outcomes
    ) {
        return rejectionOutcomeRate(
                outcomes,
                RejectionOutcome.FALSE_REJECTION,
                RejectionOutcome.CORRECT_ACCEPTANCE
        );
    }

    public static double correctAcceptanceRate(
            List<RejectionOutcome> outcomes
    ) {
        return rejectionOutcomeRate(
                outcomes,
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.FALSE_REJECTION
        );
    }

    public static double falseAcceptanceRate(
            List<RejectionOutcome> outcomes
    ) {
        return rejectionOutcomeRate(
                outcomes,
                RejectionOutcome.FALSE_ACCEPTANCE,
                RejectionOutcome.CORRECT_REJECTION
        );
    }

    private static double rejectionOutcomeRate(
            List<RejectionOutcome> outcomes,
            RejectionOutcome targetOutcome,
            RejectionOutcome complementaryOutcome
    ) {
        if (outcomes == null) {
            throw new IllegalArgumentException(
                    "Rejection outcomes must not be null"
            );
        }

        if (outcomes.stream().anyMatch(outcome -> outcome == null)) {
            throw new IllegalArgumentException(
                    "Rejection outcomes must not contain null"
            );
        }

        long targetCount = outcomes.stream()
                .filter(outcome -> outcome == targetOutcome)
                .count();

        long complementaryCount = outcomes.stream()
                .filter(outcome -> outcome == complementaryOutcome)
                .count();

        long total = targetCount + complementaryCount;

        if (total == 0) {
            return Double.NaN;
        }

        return (double) targetCount / total;
    }






}
