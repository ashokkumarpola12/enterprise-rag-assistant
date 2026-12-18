
package com.enterprise.rag.evaluation;

import com.enterprise.rag.retrieval.QuestionIntent;

import java.util.List;

public record GoldenEvaluationCase(

        String id,
        EvaluationSplit split,
        String category,
        String question,

        Boolean answerable,
        Answerability answerability,
        QuestionIntent expectedIntent,

        List<ExpectedDocument> expectedDocuments,

        List<String> requiredAnswerFacts,
        List<String> optionalAnswerFacts,
        List<String> forbiddenAnswerFacts,

        List<String> supportedParts,
        List<String> unsupportedParts,
        String expectedAnswerBehavior,

        List<String> sourceBasis,
        String reviewStatus,
        String intentNote

) {
}
