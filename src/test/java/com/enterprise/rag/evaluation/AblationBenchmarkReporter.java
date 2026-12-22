package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.retrieval.*;
import java.util.*;
public final class AblationBenchmarkReporter {
    private AblationBenchmarkReporter() {}
    public static String report(List<AblationBenchmarkResult> results) {
        var b = new StringBuilder();
        b.append("Split | Strategy | P@3 | Selected precision | Recall@3 | MRR | Primary@1 | Doc coverage | Primary coverage | Doc contamination | Section contamination | FA | FR | Mean selected | Relevant acceptance | Primary acceptance\n");
        for (var result : results) {
            var s = result.summary();
            b.append(String.format(Locale.ROOT,
                "%s | %s | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f | %.4f | %d | %d | %.4f | %.4f | %.4f%n",
                result.split(), result.config().strategy(), s.meanPrecisionAtK(),
                result.mean(AblationBenchmarkResult.QuestionResult::selectedPrecision), s.meanRecallAtK(),
                s.meanReciprocalRankAtK(), s.primarySectionAccuracyAt1(), s.meanDocumentCoverageAtK(),
                s.meanPrimarySectionCoverageAtK(), s.meanDocumentContaminationRatioAtK(),
                s.meanSectionContaminationRatioAtK(), s.falseAcceptanceCount(), s.falseRejectionCount(),
                s.meanSelectedChunks(), result.mean(AblationBenchmarkResult.QuestionResult::relevantAcceptance),
                result.mean(AblationBenchmarkResult.QuestionResult::primaryAcceptance)));
        }
        for (var result : results) {
            b.append("\nConfiguration: ").append(result.config()).append('\n');
            int[] distribution = new int[result.config().finalK()+1];
            for (var q : result.questions()) {
                distribution[q.outcome().selectedCount()]++;
                b.append(q.metrics().caseId()).append(" raw=").append(q.pool().rawRetrievedCount())
                    .append(" accepted=").append(q.pool().acceptedCount())
                    .append(" distanceFiltered=").append(q.pool().distanceFilteredCount())
                    .append(" selected=").append(q.outcome().selectedCount())
                    .append(" rejection=").append(q.metrics().rejectionOutcome()).append('\n');
                b.append("Gate: ").append(q.outcome().gateDecisions()).append('\n');
                for (var ranked : q.outcome().rankedCandidates()) {
                    b.append(q.outcome().selectedChunks().contains(ranked) ? "SELECTED " : "NOT SELECTED ")
                        .append(ranked.chunk().filename()).append(" / ").append(ranked.chunk().sectionHeading())
                        .append(" index=").append(ranked.chunk().chunkIndex())
                        .append(" distance=").append(ranked.chunk().distance())
                        .append(" semantic=").append(ranked.semanticSimilarity())
                        .append(" document=").append(ranked.documentBoost())
                        .append(" section=").append(ranked.sectionBoost())
                        .append(" score=").append(ranked.finalScore()).append('\n');
                }
            }
            b.append("Selected count distribution (index = count): ").append(Arrays.toString(distribution)).append('\n');
        }
        return b.toString();
    }
}
