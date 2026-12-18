
package com.enterprise.rag.evaluation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RetrievalMetricsTest {

    @Test
    void shouldCalculatePrecisionAt3() {

        List<Integer> retrieved = List.of(4, 0, 1);
        List<Integer> expectedRelevant = List.of(4);

        double precision = RetrievalMetrics.precisionAtK(
                retrieved,
                expectedRelevant,
                3
        );

        assertEquals(1.0 / 3.0, precision, 0.0001);
    }

    @Test
    void shouldReturnOneWhenAllTopKChunksAreRelevant() {

        List<Integer> retrieved = List.of(4, 2, 1);
        List<Integer> expectedRelevant = List.of(4, 2, 1);

        double precision = RetrievalMetrics.precisionAtK(
                retrieved,
                expectedRelevant,
                3
        );

        assertEquals(1.0, precision, 0.0001);
    }

    @Test
    void shouldReturnZeroWhenNoChunksAreRelevant() {

        List<Integer> retrieved = List.of(0, 1, 2);
        List<Integer> expectedRelevant = List.of(4);

        double precision = RetrievalMetrics.precisionAtK(
                retrieved,
                expectedRelevant,
                3
        );

        assertEquals(0.0, precision, 0.0001);
    }

    @Test
    void shouldHandleFewerResultsThanK() {

        List<Integer> retrieved = List.of(4, 0);
        List<Integer> expectedRelevant = List.of(4);

        double precision = RetrievalMetrics.precisionAtK(
                retrieved,
                expectedRelevant,
                3
        );

        // Fixed-K precision: 1 relevant result / 3 requested
        assertEquals(1.0 / 3.0, precision, 0.0001);
    }

    @Test
    void shouldRejectInvalidK() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.precisionAtK(
                        List.of(4),
                        List.of(4),
                        0
                )
        );
    }


    @Test
    void shouldCalculateRecallAt3() {

        List<Integer> retrieved = List.of(4, 0, 1);
        List<Integer> expectedRelevant = List.of(4, 2);

        double recall = RetrievalMetrics.recallAtK(
                retrieved,
                expectedRelevant,
                3
        );

        assertEquals(0.5, recall, 0.0001);
    }

    @Test
    void shouldReturnOneWhenAllRelevantChunksAreRetrieved() {

        List<Integer> retrieved = List.of(4, 2, 0);
        List<Integer> expectedRelevant = List.of(4, 2);

        double recall = RetrievalMetrics.recallAtK(
                retrieved,
                expectedRelevant,
                3
        );

        assertEquals(1.0, recall, 0.0001);
    }

    @Test
    void shouldReturnZeroWhenNoRelevantChunksAreRetrieved() {

        List<Integer> retrieved = List.of(0, 1, 3);
        List<Integer> expectedRelevant = List.of(4, 2);

        double recall = RetrievalMetrics.recallAtK(
                retrieved,
                expectedRelevant,
                3
        );

        assertEquals(0.0, recall, 0.0001);
    }

    @Test
    void shouldHandleEmptyRelevantChunks() {

        List<Integer> retrieved = List.of(0, 1, 3);
        List<Integer> expectedRelevant = List.of();

        double recall = RetrievalMetrics.recallAtK(
                retrieved,
                expectedRelevant,
                3
        );

        assertEquals(0.0, recall, 0.0001);
    }


    @Test
    void shouldNotCountSameSectionFromDifferentDocumentForPrecision() {

        DocumentSectionKey expected = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey retrieved = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        double precision = RetrievalMetrics.precisionAtK(
                List.of(retrieved),
                List.of(expected),
                1
        );

        assertEquals(0.0, precision, 0.0001);
    }

    @Test
    void shouldCalculatePrecisionAcrossMultipleDocuments() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        double precision = RetrievalMetrics.precisionAtK(
                List.of(payments, postgres, auth),
                List.of(payments, postgres),
                3
        );

        assertEquals(2.0 / 3, precision, 0.0001);
    }

    @Test
    void shouldCountMultipleRelevantChunksFromSameSectionForPrecision() {

        DocumentSectionKey aksResolution = new DocumentSectionKey(
                "04-aks-crashloopbackoff.md",
                "Resolution"
        );

        DocumentSectionKey postgresDiagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        double precision = RetrievalMetrics.precisionAtK(
                List.of(
                        aksResolution,
                        aksResolution,
                        postgresDiagnosis
                ),
                List.of(aksResolution),
                3
        );

        assertEquals(2.0 / 3, precision, 0.0001);
    }

    @Test
    void shouldCalculateDocumentAwarePrecisionWithFewerResultsThanK() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Symptoms"
        );

        double precision = RetrievalMetrics.precisionAtK(
                List.of(diagnosis, symptoms),
                List.of(diagnosis, symptoms),
                3
        );

        assertEquals(2.0 / 3, precision, 0.0001);
    }

    @Test
    void shouldNotCountSameSectionFromDifferentDocumentForRecall() {

        DocumentSectionKey expected = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey retrieved = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        double recall = RetrievalMetrics.recallAtK(
                List.of(retrieved),
                List.of(expected),
                1
        );

        assertEquals(0.0, recall, 0.0001);
    }

    @Test
    void shouldCountDuplicateRetrievedSectionsOnlyOnceForRecall() {

        DocumentSectionKey resolution = new DocumentSectionKey(
                "04-aks-crashloopbackoff.md",
                "Resolution"
        );

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "04-aks-crashloopbackoff.md",
                "Diagnosis"
        );

        double recall = RetrievalMetrics.recallAtK(
                List.of(resolution, resolution),
                List.of(resolution, diagnosis),
                2
        );

        assertEquals(0.5, recall, 0.0001);
    }

    @Test
    void shouldCalculateRecallAcrossMultipleDocuments() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        double recall = RetrievalMetrics.recallAtK(
                List.of(payments, postgres, auth),
                List.of(payments, postgres),
                3
        );

        assertEquals(1.0, recall, 0.0001);
    }

    @Test
    void shouldDeduplicateExpectedSectionsForRecall() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        double recall = RetrievalMetrics.recallAtK(
                List.of(diagnosis),
                List.of(diagnosis, diagnosis),
                1
        );

        assertEquals(1.0, recall, 0.0001);
    }


    @Test
    void shouldReturnOneWhenPrimarySectionIsRankedFirst() {

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(3, 1, 2),
                List.of(3),
                3
        );

        assertEquals(1.0, rr, 0.0001);
    }

    @Test
    void shouldReturnHalfWhenPrimarySectionIsRankedSecond() {

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(1, 3, 2),
                List.of(3),
                3
        );

        assertEquals(0.5, rr, 0.0001);
    }

    @Test
    void shouldReturnOneThirdWhenPrimarySectionIsRankedThird() {

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(1, 2, 3),
                List.of(3),
                3
        );

        assertEquals(1.0 / 3, rr, 0.0001);
    }

    @Test
    void shouldReturnZeroWhenPrimarySectionIsOutsideTopK() {

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(1, 2, 3, 4),
                List.of(4),
                3
        );

        assertEquals(0.0, rr, 0.0001);
    }

    @Test
    void shouldNotMatchPrimarySectionFromDifferentDocument() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(auth),
                List.of(postgres),
                3
        );

        assertEquals(0.0, rr, 0.0001);
    }

    @Test
    void shouldReturnFirstMatchingPrimarySectionAcrossDocuments() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(auth, postgres, payments),
                List.of(payments, postgres),
                3
        );

        assertEquals(0.5, rr, 0.0001);
    }

    @Test
    void shouldReturnZeroReciprocalRankForEmptyRetrievedResults() {

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(),
                List.of(3),
                3
        );

        assertEquals(0.0, rr, 0.0001);
    }

    @Test
    void shouldReturnZeroReciprocalRankForEmptyPrimarySections() {

        double rr = RetrievalMetrics.reciprocalRankAtK(
                List.of(1, 2, 3),
                List.of(),
                3
        );

        assertEquals(0.0, rr, 0.0001);
    }

    @Test
    void shouldRejectInvalidKForReciprocalRank() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.reciprocalRankAtK(
                        List.of(1, 2, 3),
                        List.of(3),
                        0
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.reciprocalRankAtK(
                        List.of(1, 2, 3),
                        List.of(3),
                        -1
                )
        );
    }


    @Test
    void shouldReturnOneWhenPrimarySectionMatchesFirstResult() {

        double accuracy = RetrievalMetrics.primarySectionAccuracyAt1(
                List.of(3, 1, 2),
                List.of(3)
        );

        assertEquals(1.0, accuracy, 0.0001);
    }

    @Test
    void shouldReturnZeroWhenPrimarySectionIsRankedSecond() {

        double accuracy = RetrievalMetrics.primarySectionAccuracyAt1(
                List.of(1, 3, 2),
                List.of(3)
        );

        assertEquals(0.0, accuracy, 0.0001);
    }

    @Test
    void shouldRejectDifferentDocumentWithSamePrimarySection() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        double accuracy = RetrievalMetrics.primarySectionAccuracyAt1(
                List.of(auth),
                List.of(postgres)
        );

        assertEquals(0.0, accuracy, 0.0001);
    }

    @Test
    void shouldRejectCorrectDocumentWithWrongPrimarySection() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Symptoms"
        );

        double accuracy = RetrievalMetrics.primarySectionAccuracyAt1(
                List.of(symptoms, diagnosis),
                List.of(diagnosis)
        );

        assertEquals(0.0, accuracy, 0.0001);
    }

    @Test
    void shouldMatchAnyExpectedPrimarySectionAtRankOne() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md",
                "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        double accuracy = RetrievalMetrics.primarySectionAccuracyAt1(
                List.of(postgres),
                List.of(payments, postgres)
        );

        assertEquals(1.0, accuracy, 0.0001);
    }

    @Test
    void shouldReturnZeroAccuracyForEmptyRetrievedResults() {

        double accuracy = RetrievalMetrics.primarySectionAccuracyAt1(
                List.of(),
                List.of(3)
        );

        assertEquals(0.0, accuracy, 0.0001);
    }

    @Test
    void shouldReturnZeroAccuracyForEmptyPrimarySections() {

        double accuracy = RetrievalMetrics.primarySectionAccuracyAt1(
                List.of(1, 2, 3),
                List.of()
        );

        assertEquals(0.0, accuracy, 0.0001);
    }

    @Test
    void shouldReturnFullDocumentCoverage() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.documentCoverageAtK(
                List.of(payments, postgres),
                List.of(payments, postgres),
                3
        );

        assertEquals(1.0, coverage, 0.0001);
    }

    @Test
    void shouldReturnPartialDocumentCoverage() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.documentCoverageAtK(
                List.of(payments),
                List.of(payments, postgres),
                3
        );

        assertEquals(0.5, coverage, 0.0001);
    }

    @Test
    void shouldReturnZeroWhenNoExpectedDocumentsAreRetrieved() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.documentCoverageAtK(
                List.of(auth),
                List.of(postgres),
                3
        );

        assertEquals(0.0, coverage, 0.0001);
    }

    @Test
    void shouldCountMultipleChunksFromSameDocumentOnlyOnce() {

        DocumentSectionKey paymentsDiagnosis = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey paymentsSymptoms = new DocumentSectionKey(
                "01-payments-high-latency.md", "Symptoms"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.documentCoverageAtK(
                List.of(paymentsDiagnosis, paymentsSymptoms),
                List.of(paymentsDiagnosis, postgres),
                3
        );

        assertEquals(0.5, coverage, 0.0001);
    }

    @Test
    void shouldNotCountDocumentsOutsideTopK() {

        DocumentSectionKey paymentsDiagnosis = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey paymentsSymptoms = new DocumentSectionKey(
                "01-payments-high-latency.md", "Symptoms"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.documentCoverageAtK(
                List.of(paymentsDiagnosis, paymentsSymptoms, postgres),
                List.of(paymentsDiagnosis, postgres),
                2
        );

        assertEquals(0.5, coverage, 0.0001);
    }

    @Test
    void shouldDeduplicateExpectedDocumentsForCoverage() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "01-payments-high-latency.md", "Symptoms"
        );

        double coverage = RetrievalMetrics.documentCoverageAtK(
                List.of(symptoms),
                List.of(diagnosis, symptoms),
                3
        );

        assertEquals(1.0, coverage, 0.0001);
    }

    @Test
    void shouldReturnFullPrimarySectionCoverage() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.primarySectionCoverageAtK(
                List.of(payments, postgres),
                List.of(payments, postgres),
                3
        );

        assertEquals(1.0, coverage, 0.0001);
    }

    @Test
    void shouldNotCountWrongSectionForPrimaryCoverage() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "01-payments-high-latency.md", "Symptoms"
        );

        double coverage = RetrievalMetrics.primarySectionCoverageAtK(
                List.of(symptoms),
                List.of(diagnosis),
                3
        );

        assertEquals(0.0, coverage, 0.0001);
    }

    @Test
    void shouldNotCountWrongDocumentForPrimaryCoverage() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.primarySectionCoverageAtK(
                List.of(auth),
                List.of(postgres),
                3
        );

        assertEquals(0.0, coverage, 0.0001);
    }

    @Test
    void shouldCountDuplicatePrimarySectionsOnlyOnce() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.primarySectionCoverageAtK(
                List.of(payments, payments),
                List.of(payments, postgres),
                3
        );

        assertEquals(0.5, coverage, 0.0001);
    }

    @Test
    void shouldNotCountPrimarySectionsOutsideTopK() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.primarySectionCoverageAtK(
                List.of(payments, auth, postgres),
                List.of(payments, postgres),
                2
        );

        assertEquals(0.5, coverage, 0.0001);
    }

    @Test
    void shouldReturnZeroPrimaryCoverageForEmptyResults() {

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        double coverage = RetrievalMetrics.primarySectionCoverageAtK(
                List.of(),
                List.of(payments),
                3
        );

        assertEquals(0.0, coverage, 0.0001);
    }


    @Test
    void shouldReturnZeroWhenAllRetrievedDocumentsAreRelevant() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Symptoms"
        );

        double ratio = RetrievalMetrics.documentContaminationRatioAtK(
                List.of(diagnosis, symptoms),
                List.of(diagnosis),
                3
        );

        assertEquals(0.0, ratio, 0.0001);
    }

    @Test
    void shouldCalculatePartialDocumentContamination() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Symptoms"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.documentContaminationRatioAtK(
                List.of(diagnosis, symptoms, auth),
                List.of(diagnosis),
                3
        );

        assertEquals(1.0 / 3, ratio, 0.0001);
    }

    @Test
    void shouldReturnFullDocumentContamination() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        DocumentSectionKey payments = new DocumentSectionKey(
                "01-payments-high-latency.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.documentContaminationRatioAtK(
                List.of(auth, payments),
                List.of(postgres),
                3
        );

        assertEquals(1.0, ratio, 0.0001);
    }

    @Test
    void shouldUseActualRetrievedCountForContamination() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.documentContaminationRatioAtK(
                List.of(postgres, auth),
                List.of(postgres),
                3
        );

        assertEquals(0.5, ratio, 0.0001);
    }

    @Test
    void shouldCountEveryContaminatedChunkFromSameDocument() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.documentContaminationRatioAtK(
                List.of(postgres, auth, auth),
                List.of(postgres),
                3
        );

        assertEquals(2.0 / 3, ratio, 0.0001);
    }

    @Test
    void shouldIgnoreDocumentContaminationOutsideTopK() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Symptoms"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.documentContaminationRatioAtK(
                List.of(diagnosis, symptoms, auth),
                List.of(diagnosis),
                2
        );

        assertEquals(0.0, ratio, 0.0001);
    }

    @Test
    void shouldReturnZeroDocumentContaminationForEmptyResults() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.documentContaminationRatioAtK(
                List.of(),
                List.of(postgres),
                3
        );

        assertEquals(0.0, ratio, 0.0001);
    }


    @Test
    void shouldDetectUnexpectedSectionFromCorrectDocument() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey prevention = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Prevention"
        );

        double ratio = RetrievalMetrics.sectionContaminationRatioAtK(
                List.of(prevention),
                List.of(diagnosis),
                3
        );

        assertEquals(1.0, ratio, 0.0001);
    }

    @Test
    void shouldDetectCorrectSectionFromUnexpectedDocument() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.sectionContaminationRatioAtK(
                List.of(auth),
                List.of(postgres),
                3
        );

        assertEquals(1.0, ratio, 0.0001);
    }

    @Test
    void shouldCalculateMixedSectionContamination() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey prevention = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Prevention"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.sectionContaminationRatioAtK(
                List.of(diagnosis, prevention, auth),
                List.of(diagnosis),
                3
        );

        assertEquals(2.0 / 3, ratio, 0.0001);
    }

    @Test
    void shouldReturnZeroWhenAllRetrievedSectionsAreRelevant() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey symptoms = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Symptoms"
        );

        double ratio = RetrievalMetrics.sectionContaminationRatioAtK(
                List.of(diagnosis, symptoms),
                List.of(diagnosis, symptoms),
                3
        );

        assertEquals(0.0, ratio, 0.0001);
    }

    @Test
    void shouldReturnFullContaminationWhenExpectedSectionsAreEmpty() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        double ratio = RetrievalMetrics.sectionContaminationRatioAtK(
                List.of(diagnosis),
                List.of(),
                3
        );

        assertEquals(1.0, ratio, 0.0001);
    }

    @Test
    void shouldReturnTrueWhenDocumentContaminationExists() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md", "Diagnosis"
        );

        boolean contaminated =
                RetrievalMetrics.hasDocumentContaminationAtK(
                        List.of(postgres, auth),
                        List.of(postgres),
                        3
                );

        assertTrue(contaminated);
    }

    @Test
    void shouldReturnFalseWhenDocumentContaminationDoesNotExist() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        boolean contaminated =
                RetrievalMetrics.hasDocumentContaminationAtK(
                        List.of(postgres),
                        List.of(postgres),
                        3
                );

        assertFalse(contaminated);

        assertFalse(
                RetrievalMetrics.hasDocumentContaminationAtK(
                        List.of(),
                        List.of(postgres),
                        3
                )
        );
    }

    @Test
    void shouldRejectInvalidKForContaminationMetrics() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md", "Diagnosis"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.documentContaminationRatioAtK(
                        List.of(postgres),
                        List.of(postgres),
                        0
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.sectionContaminationRatioAtK(
                        List.of(postgres),
                        List.of(postgres),
                        -1
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.hasDocumentContaminationAtK(
                        List.of(postgres),
                        List.of(postgres),
                        0
                )
        );
    }


    @Test
    void shouldClassifyCorrectAcceptanceForAnswerableQuestion() {

        RejectionOutcome outcome = RetrievalMetrics.classifyRejection(
                Answerability.ANSWERABLE,
                List.of(1, 2, 3)
        );

        assertEquals(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                outcome
        );
    }

    @Test
    void shouldClassifyFalseRejectionForAnswerableQuestion() {

        RejectionOutcome outcome = RetrievalMetrics.classifyRejection(
                Answerability.ANSWERABLE,
                List.of()
        );

        assertEquals(
                RejectionOutcome.FALSE_REJECTION,
                outcome
        );
    }

    @Test
    void shouldAcceptPartiallyAnswerableQuestionWithContext() {

        RejectionOutcome outcome = RetrievalMetrics.classifyRejection(
                Answerability.PARTIALLY_ANSWERABLE,
                List.of(1)
        );

        assertEquals(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                outcome
        );
    }

    @Test
    void shouldClassifyFalseRejectionForPartiallyAnswerableQuestion() {

        RejectionOutcome outcome = RetrievalMetrics.classifyRejection(
                Answerability.PARTIALLY_ANSWERABLE,
                List.of()
        );

        assertEquals(
                RejectionOutcome.FALSE_REJECTION,
                outcome
        );
    }

    @Test
    void shouldClassifyCorrectRejectionForUnanswerableQuestion() {

        RejectionOutcome outcome = RetrievalMetrics.classifyRejection(
                Answerability.UNANSWERABLE,
                List.of()
        );

        assertEquals(
                RejectionOutcome.CORRECT_REJECTION,
                outcome
        );
    }

    @Test
    void shouldClassifyFalseAcceptanceForUnanswerableQuestion() {

        RejectionOutcome outcome = RetrievalMetrics.classifyRejection(
                Answerability.UNANSWERABLE,
                List.of(1, 2)
        );

        assertEquals(
                RejectionOutcome.FALSE_ACCEPTANCE,
                outcome
        );
    }

    @Test
    void shouldCalculateCorrectRejectionRate() {

        List<RejectionOutcome> outcomes = List.of(
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.FALSE_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE
        );

        assertEquals(
                0.75,
                RetrievalMetrics.correctRejectionRate(outcomes),
                0.0001
        );
    }

    @Test
    void shouldCalculateFalseAcceptanceRate() {

        List<RejectionOutcome> outcomes = List.of(
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.FALSE_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE
        );

        assertEquals(
                0.25,
                RetrievalMetrics.falseAcceptanceRate(outcomes),
                0.0001
        );
    }

    @Test
    void shouldCalculateCorrectAcceptanceRate() {

        List<RejectionOutcome> outcomes = List.of(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.FALSE_REJECTION,
                RejectionOutcome.CORRECT_REJECTION
        );

        assertEquals(
                0.80,
                RetrievalMetrics.correctAcceptanceRate(outcomes),
                0.0001
        );
    }

    @Test
    void shouldCalculateFalseRejectionRate() {

        List<RejectionOutcome> outcomes = List.of(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.FALSE_REJECTION,
                RejectionOutcome.CORRECT_REJECTION
        );

        assertEquals(
                0.20,
                RetrievalMetrics.falseRejectionRate(outcomes),
                0.0001
        );
    }

    @Test
    void shouldReturnPerfectRatesForCorrectDecisions() {

        List<RejectionOutcome> outcomes = List.of(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.CORRECT_REJECTION
        );

        assertEquals(
                1.0,
                RetrievalMetrics.correctAcceptanceRate(outcomes),
                0.0001
        );

        assertEquals(
                1.0,
                RetrievalMetrics.correctRejectionRate(outcomes),
                0.0001
        );

        assertEquals(
                0.0,
                RetrievalMetrics.falseAcceptanceRate(outcomes),
                0.0001
        );

        assertEquals(
                0.0,
                RetrievalMetrics.falseRejectionRate(outcomes),
                0.0001
        );
    }


    @Test
    void shouldReturnNaNWhenNoUnanswerableQuestionsExist() {

        List<RejectionOutcome> outcomes = List.of(
                RejectionOutcome.CORRECT_ACCEPTANCE,
                RejectionOutcome.FALSE_REJECTION
        );

        assertTrue(Double.isNaN(
                RetrievalMetrics.correctRejectionRate(outcomes)
        ));

        assertTrue(Double.isNaN(
                RetrievalMetrics.falseAcceptanceRate(outcomes)
        ));
    }

    @Test
    void shouldReturnNaNWhenNoAnswerableQuestionsExist() {

        List<RejectionOutcome> outcomes = List.of(
                RejectionOutcome.CORRECT_REJECTION,
                RejectionOutcome.FALSE_ACCEPTANCE
        );

        assertTrue(Double.isNaN(
                RetrievalMetrics.correctAcceptanceRate(outcomes)
        ));

        assertTrue(Double.isNaN(
                RetrievalMetrics.falseRejectionRate(outcomes)
        ));
    }

    @Test
    void shouldReturnNaNForEmptyRejectionOutcomes() {

        List<RejectionOutcome> outcomes = List.of();

        assertTrue(Double.isNaN(
                RetrievalMetrics.correctRejectionRate(outcomes)
        ));

        assertTrue(Double.isNaN(
                RetrievalMetrics.falseRejectionRate(outcomes)
        ));

        assertTrue(Double.isNaN(
                RetrievalMetrics.correctAcceptanceRate(outcomes)
        ));

        assertTrue(Double.isNaN(
                RetrievalMetrics.falseAcceptanceRate(outcomes)
        ));
    }

    @Test
    void shouldRejectInvalidClassificationInputs() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.classifyRejection(
                        null,
                        List.of()
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.classifyRejection(
                        Answerability.ANSWERABLE,
                        null
                )
        );
    }

    @Test
    void shouldRejectInvalidAggregationInputs() {

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.correctRejectionRate(null)
        );

        List<RejectionOutcome> invalidOutcomes =
                java.util.Arrays.asList(
                        RejectionOutcome.CORRECT_REJECTION,
                        null
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> RetrievalMetrics.correctRejectionRate(
                        invalidOutcomes
                )
        );
    }




}
