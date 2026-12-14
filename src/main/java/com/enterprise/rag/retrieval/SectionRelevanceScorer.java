
package com.enterprise.rag.retrieval;

import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class SectionRelevanceScorer {

    public double score(QuestionIntent intent,
                        String sectionHeading) {

        if (intent == null || sectionHeading == null
                || sectionHeading.isBlank()) {
            return 0.0;
        }

        String section = sectionHeading
                .trim()
                .toLowerCase(Locale.ROOT);

        return switch (intent) {

            case SYMPTOMS -> switch (section) {
                case "symptoms" -> 0.20;
                case "likely causes" -> 0.05;
                default -> 0.0;
            };

            case LIKELY_CAUSES -> switch (section) {
                case "likely causes" -> 0.20;
                case "diagnosis" -> 0.10;
                case "symptoms" -> 0.05;
                default -> 0.0;
            };

            case DIAGNOSIS -> switch (section) {
                case "diagnosis" -> 0.20;
                case "likely causes" -> 0.10;
                case "resolution" -> 0.05;
                case "symptoms" -> 0.02;
                default -> 0.0;
            };

            case RESOLUTION -> switch (section) {
                case "resolution" -> 0.20;
                case "diagnosis" -> 0.10;
                case "likely causes", "verification" -> 0.05;
                default -> 0.0;
            };

            case VERIFICATION -> switch (section) {
                case "verification" -> 0.20;
                case "resolution" -> 0.10;
                case "diagnosis" -> 0.05;
                default -> 0.0;
            };

            case PREVENTION -> switch (section) {
                case "prevention" -> 0.20;
                case "likely causes" -> 0.10;
                case "verification" -> 0.05;
                default -> 0.0;
            };

            case GENERAL -> 0.0;
        };
    }
}
