
package com.enterprise.rag.evaluation;

import java.util.List;
import java.util.Map;

public record GoldenEvaluationDataset(

        String version,
        String date,
        String status,

        Map<String, Object> corpus,

        List<String> notes,
        List<String> limitations,

        Map<String, Object> answerabilityDefinitions,
        Map<String, Object> hallucinationScoring,
        Map<String, Object> factScoring,

        List<GoldenEvaluationCase> cases

) {
}
