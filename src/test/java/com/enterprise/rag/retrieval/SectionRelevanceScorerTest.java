
package com.enterprise.rag.retrieval;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SectionRelevanceScorerTest {

    private final SectionRelevanceScorer scorer =
            new SectionRelevanceScorer();

    private static final double DELTA = 0.000001;

    @ParameterizedTest
    @CsvSource({
        "SYMPTOMS, Symptoms",
        "LIKELY_CAUSES, Likely causes",
        "DIAGNOSIS, Diagnosis",
        "RESOLUTION, Resolution",
        "VERIFICATION, Verification",
        "PREVENTION, Prevention"
    })
    void shouldAssignPrimarySectionBoost(
            QuestionIntent intent,
            String sectionHeading) {

        assertEquals(
                0.20,
                scorer.score(intent, sectionHeading),
                DELTA
        );
    }

    @ParameterizedTest
    @CsvSource({
        "SYMPTOMS, Likely causes, 0.05",

        "LIKELY_CAUSES, Diagnosis, 0.10",
        "LIKELY_CAUSES, Symptoms, 0.05",

        "DIAGNOSIS, Likely causes, 0.10",
        "DIAGNOSIS, Resolution, 0.05",
        "DIAGNOSIS, Symptoms, 0.02",

        "RESOLUTION, Diagnosis, 0.10",
        "RESOLUTION, Likely causes, 0.05",
        "RESOLUTION, Verification, 0.05",

        "VERIFICATION, Resolution, 0.10",
        "VERIFICATION, Diagnosis, 0.05",

        "PREVENTION, Likely causes, 0.10",
        "PREVENTION, Verification, 0.05"
    })
    void shouldAssignSupportingSectionBoost(
            QuestionIntent intent,
            String sectionHeading,
            double expectedScore) {

        assertEquals(
                expectedScore,
                scorer.score(intent, sectionHeading),
                DELTA
        );
    }

    @ParameterizedTest
    @CsvSource({
        "SYMPTOMS, Resolution",
        "LIKELY_CAUSES, Prevention",
        "DIAGNOSIS, Verification",
        "RESOLUTION, Symptoms",
        "VERIFICATION, Likely causes",
        "PREVENTION, Diagnosis"
    })
    void shouldReturnZeroForUnrelatedSections(
            QuestionIntent intent,
            String sectionHeading) {

        assertEquals(
                0.0,
                scorer.score(intent, sectionHeading),
                DELTA
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Symptoms",
        "Likely causes",
        "Diagnosis",
        "Resolution",
        "Verification",
        "Prevention"
    })
    void shouldReturnZeroForGeneralIntent(
            String sectionHeading) {

        assertEquals(
                0.0,
                scorer.score(
                        QuestionIntent.GENERAL,
                        sectionHeading
                ),
                DELTA
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t", "\n"})
    void shouldHandleMissingSectionMetadata(
            String sectionHeading) {

        assertEquals(
                0.0,
                scorer.score(
                        QuestionIntent.DIAGNOSIS,
                        sectionHeading
                ),
                DELTA
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "DIAGNOSIS",
        "diagnosis",
        "  Diagnosis  "
    })
    void shouldNormalizeSectionHeading(
            String sectionHeading) {

        assertEquals(
                0.20,
                scorer.score(
                        QuestionIntent.DIAGNOSIS,
                        sectionHeading
                ),
                DELTA
        );
    }

    @Test
    void shouldHandleNullIntent() {

        assertEquals(
                0.0,
                scorer.score(null, "Diagnosis"),
                DELTA
        );
    }

    @Test
    void shouldHandleUnknownSectionHeading() {

        assertEquals(
                0.0,
                scorer.score(
                        QuestionIntent.RESOLUTION,
                        "Architecture Overview"
                ),
                DELTA
        );
    }
}
