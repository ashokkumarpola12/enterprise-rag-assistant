package com.enterprise.rag.evaluation;

import com.enterprise.rag.dto.SemanticSearchResponse;
import com.enterprise.rag.retrieval.*;
import java.util.*;
public record AblationBenchmarkResult(EvaluationSplit split, RetrievalConfig config,
        List<QuestionResult> questions) {
    public AblationBenchmarkResult { questions = List.copyOf(questions); }
    public record QuestionResult(CandidatePool pool, RetrievalOutcome outcome,
                                 RetrievalEvaluationResult metrics) {
        public double selectedPrecision() {
            return !metrics.isRetrievalQualityApplicable() ? Double.NaN :
                metrics.selectedChunkCount() == 0 ? 0.0 :
                metrics.precisionAtK() * metrics.topK() / metrics.selectedChunkCount();
        }
        public double relevantAcceptance() {
            return acceptance(metrics.expectedRelevantSections());
        }
        public double primaryAcceptance() {
            return acceptance(metrics.expectedPrimarySections());
        }
        private double acceptance(List<DocumentSectionKey> expected) {
            if (!metrics.isRetrievalQualityApplicable()) return Double.NaN;
            return RetrievalMetrics.recallAtK(EvaluationSectionMapper.toRetrievedSections(
                    pool.acceptedCandidates()), expected, configK());
        }
        private int configK() { return outcome.config().candidateK(); }
    }
    public RetrievalEvaluationSummary summary() {
        return RetrievalMetricsAggregator.aggregate(questions.stream().map(QuestionResult::metrics).toList());
    }
    public double mean(java.util.function.ToDoubleFunction<QuestionResult> metric) {
        return questions.stream().filter(q -> q.metrics().isRetrievalQualityApplicable())
                .mapToDouble(metric).average().orElse(Double.NaN);
    }
}
