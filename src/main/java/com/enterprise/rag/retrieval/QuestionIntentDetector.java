package com.enterprise.rag.retrieval;

import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class QuestionIntentDetector {

    public QuestionIntent detect(String question) {

        if (question == null || question.isBlank()) {
            return QuestionIntent.GENERAL;
        }

        String normalizedQuestion =
                question.toLowerCase(Locale.ROOT).trim();

        if (containsAny(normalizedQuestion,
                "prevent", "avoid", "proactive",
                "before customers", "monitor to catch")) {

            return QuestionIntent.PREVENTION;
        }

        if (containsAny(normalizedQuestion,
                "how do i confirm", "how do i verify",
                "how to verify", "confirm recovery",
                "verify recovery", "has recovered")) {

            return QuestionIntent.VERIFICATION;
        }

        if (containsAny(normalizedQuestion,
                "what should i do", "what do i do",
                "how do i fix", "how to fix",
                "how do i resolve", "safe fix",
                "how to resolve", "how do i recover")) {

            return QuestionIntent.RESOLUTION;
        }

        if (containsAny(normalizedQuestion,
                "diagnose", "troubleshoot",
                "check first", "how do i tell",
                "how do i investigate", "how to investigate")) {

            return QuestionIntent.DIAGNOSIS;
        }

        if (containsAny(normalizedQuestion,
                "most likely cause", "root cause",
                "what causes", "why is",
                "why are", "why does", "why do")) {

            return QuestionIntent.LIKELY_CAUSES;
        }

        if (containsAny(normalizedQuestion,
                "symptoms", "what are the signs",
                "indicators", "how does it manifest")) {

            return QuestionIntent.SYMPTOMS;
        }

        return QuestionIntent.GENERAL;
    }

    private boolean containsAny(String question,
                                String... keywords) {

        for (String keyword : keywords) {
            if (question.contains(keyword)) {
                return true;
            }
        }

        return false;
    }
}
