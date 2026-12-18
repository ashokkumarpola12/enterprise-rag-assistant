
package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class RetrievalBenchmarkReporter {

    private RetrievalBenchmarkReporter() {
    }

    public static String generateReport(
            RetrievalBenchmarkResult result
    ) {

        Objects.requireNonNull(
                result,
                "Benchmark result must not be null"
        );

        StringBuilder report = new StringBuilder();

        appendBenchmarkConfiguration(
                report,
                result.summary()
        );

        appendDatasetDistribution(
                report,
                result.summary()
        );

        appendQuestionResults(
                report,
                result.questionResults()
        );

        appendAggregateSummary(
                report,
                result.summary()
        );

        appendFailureDiagnostics(
                report,
                result
        );

        return report.toString();
    }


    private static void appendBenchmarkConfiguration(
            StringBuilder report,
            RetrievalEvaluationSummary summary
    ) {

        appendHeading(
                report,
                "RETRIEVAL BENCHMARK CONFIGURATION"
        );

        appendField(
                report,
                "Evaluation split",
                summary.split()
        );

        appendField(
                report,
                "Retrieval strategy",
                summary.retrievalStrategy()
        );

        appendField(
                report,
                "Top K",
                summary.topK()
        );

        appendField(
                report,
                "Maximum cosine distance",
                formatDecimal(summary.maxDistance())
        );

        appendField(
                report,
                "Total questions",
                summary.totalQuestions()
        );
    }


    private static void appendDatasetDistribution(
            StringBuilder report,
            RetrievalEvaluationSummary summary
    ) {

        appendHeading(
                report,
                "DATASET DISTRIBUTION"
        );

        appendField(
                report,
                "Answerable questions",
                summary.answerableQuestions()
        );

        appendField(
                report,
                "Partially answerable questions",
                summary.partiallyAnswerableQuestions()
        );

        appendField(
                report,
                "Unanswerable questions",
                summary.unanswerableQuestions()
        );

        appendField(
                report,
                "Quality applicable questions",
                summary.qualityApplicableQuestions()
        );

        appendField(
                report,
                "Expected acceptance questions",
                summary.expectedAcceptanceQuestions()
        );

        appendField(
                report,
                "Expected rejection questions",
                summary.expectedRejectionQuestions()
        );
    }

    private static void appendQuestionResults(
            StringBuilder report,
            List<RetrievalEvaluationResult> results
    ) {

        appendHeading(
                report,
                "INDIVIDUAL QUESTION EVALUATION"
        );

        for (int index = 0; index < results.size(); index++) {

            RetrievalEvaluationResult result =
                    results.get(index);

            report.append("\n")
                    .append("-".repeat(80))
                    .append("\n");

            report.append("QUESTION ")
                    .append(index + 1)
                    .append(" OF ")
                    .append(results.size())
                    .append("\n\n");

            appendField(
                    report,
                    "Case ID",
                    result.caseId()
            );

            appendField(
                    report,
                    "Category",
                    result.category()
            );

            appendField(
                    report,
                    "Question",
                    result.question()
            );

            appendField(
                    report,
                    "Answerability",
                    result.answerability()
            );

            appendField(
                    report,
                    "Rejection outcome",
                    result.rejectionOutcome()
            );

            appendField(
                    report,
                    "Raw retrieved chunks",
                    result.rawRetrievedCount()
            );

            appendField(
                    report,
                    "Selected chunks",
                    result.selectedChunkCount()
            );

            appendField(
                    report,
                    "Filtered chunks",
                    result.rawRetrievedCount()
                            - result.selectedChunkCount()
            );

            appendExpectedSections(
                    report,
                    "Expected relevant sections",
                    result.expectedRelevantSections()
            );

            appendExpectedSections(
                    report,
                    "Expected primary sections",
                    result.expectedPrimarySections()
            );

            appendRetrievedChunks(
                    report,
                    "RAW RETRIEVAL RANKING",
                    result.rawRetrievedChunks(),
                    result
            );

            appendRetrievedChunks(
                    report,
                    "SELECTED RETRIEVAL RANKING",
                    result.selectedChunks(),
                    result
            );

            appendQuestionMetrics(report, result);
        }
    }


    private static void appendExpectedSections(
            StringBuilder report,
            String heading,
            List<DocumentSectionKey> sections
    ) {

        report.append("\n")
                .append(heading)
                .append(":\n");

        if (sections.isEmpty()) {

            report.append("  None\n");

            return;
        }

        for (DocumentSectionKey section : sections) {

            report.append("  - ")
                    .append(section.filename())
                    .append(" | ")
                    .append(section.sectionHeading())
                    .append("\n");
        }
    }


    private static String classifyChunkRelevance(
            SemanticSearchResponse chunk,
            RetrievalEvaluationResult result
    ) {

        if (!result.isRetrievalQualityApplicable()) {

            return "NOT_APPLICABLE";
        }

        DocumentSectionKey sectionKey =
                new DocumentSectionKey(
                        chunk.filename(),
                        chunk.sectionHeading()
                );

        if (result.expectedPrimarySections()
                .contains(sectionKey)) {

            return "PRIMARY_SECTION";
        }

        if (result.expectedRelevantSections()
                .contains(sectionKey)) {

            return "RELEVANT_SECTION";
        }

        boolean expectedDocument =
                result.expectedRelevantSections()
                        .stream()
                        .anyMatch(section ->
                                section.filename()
                                        .equals(chunk.filename())
                        );

        if (expectedDocument) {

            return "UNEXPECTED_SECTION";
        }

        return "UNEXPECTED_DOCUMENT";
    }


    private static void appendRetrievedChunks(
            StringBuilder report,
            String heading,
            List<SemanticSearchResponse> chunks,
            RetrievalEvaluationResult result
    ) {

        report.append("\n")
                .append(heading)
                .append("\n");

        if (chunks.isEmpty()) {

            report.append("  No chunks retrieved\n");

            return;
        }

        for (int index = 0; index < chunks.size(); index++) {

            SemanticSearchResponse chunk =
                    chunks.get(index);

            boolean selected =
                    result.selectedChunks()
                            .stream()
                            .anyMatch(selectedChunk ->
                                    selectedChunk.id()
                                            .equals(chunk.id())
                            );

            String relevance =
                    classifyChunkRelevance(
                            chunk,
                            result
                    );

            report.append("  Rank ")
                    .append(index + 1)
                    .append("\n");

            report.append("    Chunk ID: ")
                    .append(chunk.id())
                    .append("\n");

            report.append("    Document: ")
                    .append(chunk.filename())
                    .append("\n");

            report.append("    Section: ")
                    .append(chunk.sectionHeading())
                    .append("\n");

            report.append("    Chunk index: ")
                    .append(chunk.chunkIndex())
                    .append("\n");

            report.append("    Cosine distance: ")
                    .append(formatDecimal(chunk.distance()))
                    .append("\n");

            report.append("    Relevance: ")
                    .append(relevance)
                    .append("\n");

            report.append("    Selection: ")
                    .append(selected ? "SELECTED" : "FILTERED")
                    .append("\n\n");
        }
    }

    private static void appendQuestionMetrics(
            StringBuilder report,
            RetrievalEvaluationResult result
    ) {

        report.append("\nQUESTION METRICS\n");

        appendField(
                report,
                "Precision@K",
                formatPercentage(result.precisionAtK())
        );

        appendField(
                report,
                "Recall@K",
                formatPercentage(result.recallAtK())
        );

        appendField(
                report,
                "Reciprocal rank@K",
                formatDecimal(result.reciprocalRankAtK())
        );

        appendField(
                report,
                "Primary section accuracy@1",
                formatPercentage(
                        result.primarySectionAccuracyAt1()
                )
        );

        appendField(
                report,
                "Document coverage@K",
                formatPercentage(
                        result.documentCoverageAtK()
                )
        );

        appendField(
                report,
                "Primary section coverage@K",
                formatPercentage(
                        result.primarySectionCoverageAtK()
                )
        );

        appendField(
                report,
                "Document contamination ratio@K",
                formatPercentage(
                        result.documentContaminationRatioAtK()
                )
        );

        appendField(
                report,
                "Section contamination ratio@K",
                formatPercentage(
                        result.sectionContaminationRatioAtK()
                )
        );

        appendField(
                report,
                "Document contaminated",
                result.isRetrievalQualityApplicable()
                        ? Boolean.toString(
                        result.documentContaminated()
                )
                        : "N/A"
        );

        appendField(
                report,
                "Rejection outcome",
                result.rejectionOutcome()
        );
    }

    private static void appendAggregateSummary(
            StringBuilder report,
            RetrievalEvaluationSummary summary
    ) {

        appendHeading(
                report,
                "AGGREGATE BENCHMARK SUMMARY"
        );

        report.append("\nRETRIEVAL STATISTICS\n");

        appendField(
                report,
                "Total raw retrieved chunks",
                summary.totalRawRetrievedChunks()
        );

        appendField(
                report,
                "Total selected chunks",
                summary.totalSelectedChunks()
        );

        appendField(
                report,
                "Total filtered chunks",
                summary.totalFilteredChunks()
        );

        appendField(
                report,
                "Mean raw retrieved chunks",
                formatDecimal(
                        summary.meanRawRetrievedChunks()
                )
        );

        appendField(
                report,
                "Mean selected chunks",
                formatDecimal(
                        summary.meanSelectedChunks()
                )
        );

        report.append("\nRELEVANCE AND RANKING METRICS\n");

        appendField(
                report,
                "Mean Precision@K",
                formatPercentage(
                        summary.meanPrecisionAtK()
                )
        );

        appendField(
                report,
                "Mean Recall@K",
                formatPercentage(
                        summary.meanRecallAtK()
                )
        );

        appendField(
                report,
                "MRR@K",
                formatDecimal(
                        summary.meanReciprocalRankAtK()
                )
        );

        appendField(
                report,
                "Primary section accuracy@1",
                formatPercentage(
                        summary.primarySectionAccuracyAt1()
                )
        );

        report.append("\nCOVERAGE METRICS\n");

        appendField(
                report,
                "Mean document coverage@K",
                formatPercentage(
                        summary.meanDocumentCoverageAtK()
                )
        );

        appendField(
                report,
                "Mean primary section coverage@K",
                formatPercentage(
                        summary.meanPrimarySectionCoverageAtK()
                )
        );

        report.append("\nCONTAMINATION METRICS\n");

        appendField(
                report,
                "Mean document contamination ratio@K",
                formatPercentage(
                        summary.meanDocumentContaminationRatioAtK()
                )
        );

        appendField(
                report,
                "Mean section contamination ratio@K",
                formatPercentage(
                        summary.meanSectionContaminationRatioAtK()
                )
        );

        appendField(
                report,
                "Document contaminated questions",
                summary.documentContaminatedQuestions()
        );

        appendField(
                report,
                "Document contamination rate",
                formatPercentage(
                        summary.documentContaminationRate()
                )
        );

        report.append("\nREJECTION METRICS\n");

        appendField(
                report,
                "Correct acceptance count",
                summary.correctAcceptanceCount()
        );

        appendField(
                report,
                "False acceptance count",
                summary.falseAcceptanceCount()
        );

        appendField(
                report,
                "Correct rejection count",
                summary.correctRejectionCount()
        );

        appendField(
                report,
                "False rejection count",
                summary.falseRejectionCount()
        );

        appendField(
                report,
                "Correct acceptance rate",
                formatPercentage(
                        summary.correctAcceptanceRate()
                )
        );

        appendField(
                report,
                "False acceptance rate",
                formatPercentage(
                        summary.falseAcceptanceRate()
                )
        );

        appendField(
                report,
                "Correct rejection rate",
                formatPercentage(
                        summary.correctRejectionRate()
                )
        );

        appendField(
                report,
                "False rejection rate",
                formatPercentage(
                        summary.falseRejectionRate()
                )
        );

        appendField(
                report,
                "Rejection decision accuracy",
                formatPercentage(
                        summary.rejectionDecisionAccuracy()
                )
        );
    }


    private static void appendFailureDiagnostics(
            StringBuilder report,
            RetrievalBenchmarkResult result
    ) {

        appendHeading(
                report,
                "FAILURE DIAGNOSTICS"
        );

        appendProblematicQuestions(
                report,
                "FALSE REJECTIONS",
                result.falseRejections()
        );

        appendProblematicQuestions(
                report,
                "FALSE ACCEPTANCES",
                result.falseAcceptances()
        );

        appendProblematicQuestions(
                report,
                "DOCUMENT CONTAMINATION",
                result.contaminatedQuestions()
        );

        List<RetrievalEvaluationResult> missingPrimarySections =
                result.questionResults()
                        .stream()
                        .filter(
                                RetrievalEvaluationResult
                                        ::isRetrievalQualityApplicable
                        )
                        .filter(question ->
                                question.primarySectionCoverageAtK()
                                        < 1.0
                        )
                        .toList();

        appendProblematicQuestions(
                report,
                "INCOMPLETE PRIMARY SECTION COVERAGE",
                missingPrimarySections
        );

        List<RetrievalEvaluationResult> incorrectTopRank =
                result.questionResults()
                        .stream()
                        .filter(
                                RetrievalEvaluationResult
                                        ::isRetrievalQualityApplicable
                        )
                        .filter(question ->
                                question.primarySectionAccuracyAt1()
                                        == 0.0
                        )
                        .toList();

        appendProblematicQuestions(
                report,
                "INCORRECT OR MISSING TOP-RANKED PRIMARY SECTION",
                incorrectTopRank
        );
    }


    private static void appendProblematicQuestions(
            StringBuilder report,
            String heading,
            List<RetrievalEvaluationResult> results
    ) {

        report.append("\n")
                .append(heading)
                .append(" (")
                .append(results.size())
                .append(")\n");

        if (results.isEmpty()) {

            report.append("  None\n");

            return;
        }

        for (RetrievalEvaluationResult result : results) {

            report.append("  - ")
                    .append(result.caseId())
                    .append(" | ")
                    .append(result.question())
                    .append("\n");
        }
    }


    private static void appendHeading(
            StringBuilder report,
            String heading
    ) {

        report.append("\n")
                .append("=".repeat(80))
                .append("\n")
                .append(heading)
                .append("\n")
                .append("=".repeat(80))
                .append("\n");
    }

    private static void appendField(
            StringBuilder report,
            String label,
            Object value
    ) {

        report.append(label)
                .append(": ")
                .append(value)
                .append("\n");
    }

    private static String formatPercentage(double value) {

        if (!Double.isFinite(value)) {

            return "N/A";
        }

        return String.format(
                Locale.ROOT,
                "%.2f%%",
                value * 100.0
        );
    }

    private static String formatDecimal(double value) {

        if (!Double.isFinite(value)) {

            return "N/A";
        }

        return String.format(
                Locale.ROOT,
                "%.6f",
                value
        );
    }


}
