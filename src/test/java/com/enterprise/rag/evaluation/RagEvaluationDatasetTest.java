
package com.enterprise.rag.evaluation;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RagEvaluationDatasetTest {

    private final GoldenDatasetLoader datasetLoader =
            new GoldenDatasetLoader();

    @Test
    void shouldLoadGoldenEvaluationDataset() {

        GoldenEvaluationDataset dataset =
                datasetLoader.load();

        assertNotNull(dataset);

        assertEquals("1.1-draft", dataset.version());

        assertNotNull(dataset.cases());

        assertEquals(47, dataset.cases().size());

        System.out.println(
                "Dataset version: " + dataset.version()
        );

        System.out.println(
                "Total evaluation cases: " + dataset.cases().size()
        );
    }


    @Test
    void shouldLoadRegressionCases() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.loadBySplit(
                        EvaluationSplit.REGRESSION
                );

        assertEquals(10, cases.size());

        assertTrue(cases.stream().allMatch(
                testCase -> testCase.split()
                        == EvaluationSplit.REGRESSION
        ));

        System.out.println(
                "Regression cases: " + cases.size()
        );
    }

    @Test
    void shouldLoadDevelopmentCases() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.loadBySplit(
                        EvaluationSplit.DEVELOPMENT
                );

        assertEquals(22, cases.size());

        assertTrue(cases.stream().allMatch(
                testCase -> testCase.split()
                        == EvaluationSplit.DEVELOPMENT
        ));

        System.out.println(
                "Development cases: " + cases.size()
        );
    }

    @Test
    void shouldLoadHeldOutCases() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.loadBySplit(
                        EvaluationSplit.HELD_OUT
                );

        assertEquals(15, cases.size());

        assertTrue(cases.stream().allMatch(
                testCase -> testCase.split()
                        == EvaluationSplit.HELD_OUT
        ));

        System.out.println(
                "Held-out cases: " + cases.size()
        );
    }

    @Test
    void shouldHaveUniqueEvaluationIds() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.load().cases();

        Set<String> uniqueIds = new HashSet<>();

        for (GoldenEvaluationCase testCase : cases) {

            assertNotNull(testCase.id(),
                    "Evaluation ID must not be null");

            assertFalse(testCase.id().isBlank(),
                    "Evaluation ID must not be blank");

            assertTrue(uniqueIds.add(testCase.id()),
                    "Duplicate evaluation ID: " + testCase.id());
        }

        assertEquals(cases.size(), uniqueIds.size());

        System.out.println(
                "Unique evaluation IDs: " + uniqueIds.size()
        );
    }


    @Test
    void shouldHaveUniqueEvaluationQuestions() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.load().cases();

        Set<String> uniqueQuestions = new HashSet<>();

        for (GoldenEvaluationCase testCase : cases) {

            assertNotNull(testCase.question(),
                    "Question must not be null: " + testCase.id());

            assertFalse(testCase.question().isBlank(),
                    "Question must not be blank: " + testCase.id());

            String normalizedQuestion = testCase.question()
                    .strip()
                    .toLowerCase(Locale.ROOT)
                    .replaceAll("\\s+", " ");

            assertTrue(uniqueQuestions.add(normalizedQuestion),
                    "Duplicate question: " + testCase.id()
                            + " - " + testCase.question());
        }

        assertEquals(cases.size(), uniqueQuestions.size());

        System.out.println(
                "Unique evaluation questions: "
                        + uniqueQuestions.size()
        );
    }


    @Test
    void shouldHaveAllMandatoryFields() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.load().cases();

        for (GoldenEvaluationCase testCase : cases) {

            String caseId = testCase.id();

            assertAll("Mandatory fields for: " + caseId,

                    () -> assertNotNull(
                            testCase.split(),
                            "Split must not be null"
                    ),

                    () -> assertTrue(
                            testCase.category() != null
                                    && !testCase.category().isBlank(),
                            "Category must not be null or blank"
                    ),
                    () -> assertNotNull(
                            testCase.answerable(),
                            "Answerable flag must not be null"
                    ),

                    () -> assertNotNull(
                            testCase.answerability(),
                            "Answerability must not be null"
                    ),

                    () -> assertNotNull(
                            testCase.expectedIntent(),
                            "Expected intent must not be null"
                    ),

                    () -> assertNotNull(
                            testCase.expectedDocuments(),
                            "Expected documents must not be null"
                    ),

                    () -> assertNotNull(
                            testCase.requiredAnswerFacts(),
                            "Required answer facts must not be null"
                    ),

                    () -> assertNotNull(
                            testCase.optionalAnswerFacts(),
                            "Optional answer facts must not be null"
                    ),

                    () -> assertNotNull(
                            testCase.forbiddenAnswerFacts(),
                            "Forbidden answer facts must not be null"
                    ),

                    () -> assertNotNull(
                            testCase.sourceBasis(),
                            "Source basis must not be null"
                    ),

                    () -> assertTrue(
                            testCase.reviewStatus() != null
                                    && !testCase.reviewStatus().isBlank(),
                            "Review status must not be null or blank"
                    )
            );
        }

        System.out.println(
                "Mandatory fields validated for "
                        + cases.size() + " evaluation cases"
        );
    }

    @Test
    void shouldHaveCorrectAnswerabilityDistribution() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.load().cases();

        long answerableCount = cases.stream()
                .filter(testCase -> testCase.answerability()
                        == Answerability.ANSWERABLE)
                .count();

        long partiallyAnswerableCount = cases.stream()
                .filter(testCase -> testCase.answerability()
                        == Answerability.PARTIALLY_ANSWERABLE)
                .count();

        long unanswerableCount = cases.stream()
                .filter(testCase -> testCase.answerability()
                        == Answerability.UNANSWERABLE)
                .count();

        assertEquals(37, answerableCount);
        assertEquals(6, partiallyAnswerableCount);
        assertEquals(4, unanswerableCount);

        assertEquals(cases.size(),
                answerableCount
                        + partiallyAnswerableCount
                        + unanswerableCount);

        System.out.println("Answerable cases: "
                + answerableCount);

        System.out.println("Partially answerable cases: "
                + partiallyAnswerableCount);

        System.out.println("Unanswerable cases: "
                + unanswerableCount);
    }

    @Test
    void shouldHaveConsistentAnswerability() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.load().cases();

        for (GoldenEvaluationCase testCase : cases) {

            String caseId = testCase.id();
            assertNotNull(
                    testCase.answerable(),
                    "Answerable flag must not be null: " + caseId
            );

            switch (testCase.answerability()) {

                case ANSWERABLE, PARTIALLY_ANSWERABLE -> {

                    assertTrue(testCase.answerable(),
                            "Expected answerable=true: " + caseId);

                    assertFalse(
                            testCase.expectedDocuments().isEmpty(),
                            "Expected supporting documents: " + caseId
                    );
                }

                case UNANSWERABLE -> {

                    assertFalse(testCase.answerable(),
                            "Expected answerable=false: " + caseId);

                    assertTrue(
                            testCase.expectedDocuments().isEmpty(),
                            "Unexpected supporting documents: " + caseId
                    );
                }
            }

            assertFalse(
                    testCase.requiredAnswerFacts().isEmpty(),
                    "Required answer facts must not be empty: " + caseId
            );
        }

        System.out.println(
                "Answerability consistency validated for "
                        + cases.size() + " evaluation cases"
        );
    }

    @Test
    void shouldHaveValidPartiallyAnswerableCases() {

        List<GoldenEvaluationCase> cases =
                datasetLoader.load().cases();

        int validatedCount = 0;

        for (GoldenEvaluationCase testCase : cases) {

            if (testCase.answerability()
                    != Answerability.PARTIALLY_ANSWERABLE) {
                continue;
            }

            String caseId = testCase.id();

            assertAll("Partial answerability: " + caseId,

                    () -> assertTrue(
                            testCase.supportedParts() != null
                                    && !testCase.supportedParts().isEmpty(),
                            "Supported parts must not be empty"
                    ),

                    () -> assertTrue(
                            testCase.unsupportedParts() != null
                                    && !testCase.unsupportedParts().isEmpty(),
                            "Unsupported parts must not be empty"
                    ),

                    () -> assertTrue(
                            testCase.expectedAnswerBehavior() != null
                                    && !testCase.expectedAnswerBehavior().isBlank(),
                            "Expected answer behavior must not be blank"
                    )
            );

            validatedCount++;
        }

        assertEquals(6, validatedCount);

        System.out.println(
                "Partially answerable cases validated: "
                        + validatedCount
        );
    }


    private Map<String, Set<String>> buildDocumentSectionLookup(
            GoldenEvaluationDataset dataset) {

        Map<String, Set<String>> documentSectionLookup =
                new HashMap<>();

        assertNotNull(dataset.corpus(),
                "Corpus metadata must not be null");

        Object filesObject = dataset.corpus().get("files");

        assertTrue(filesObject instanceof List<?>,
                "Corpus files must be a list");

        List<?> files = (List<?>) filesObject;

        assertFalse(files.isEmpty(),
                "Corpus files must not be empty");

        for (Object fileObject : files) {

            assertTrue(fileObject instanceof Map<?, ?>,
                    "Corpus file must be an object");

            Map<?, ?> file = (Map<?, ?>) fileObject;

            Object filenameObject = file.get("filename");

            assertTrue(filenameObject instanceof String,
                    "Filename must be a string");

            String filename = (String) filenameObject;

            assertFalse(filename.isBlank(),
                    "Filename must not be blank");

            Object sectionsObject = file.get("sections");

            assertTrue(sectionsObject instanceof List<?>,
                    "Sections must be a list: " + filename);

            List<?> sections = (List<?>) sectionsObject;

            assertFalse(sections.isEmpty(),
                    "Sections must not be empty: " + filename);

            Set<String> sectionNames = new HashSet<>();

            for (Object sectionObject : sections) {

                assertTrue(sectionObject instanceof String,
                        "Section must be a string: " + filename);

                String section = (String) sectionObject;

                assertFalse(section.isBlank(),
                        "Section must not be blank: " + filename);

                assertTrue(sectionNames.add(section),
                        "Duplicate section: " + filename
                                + " - " + section);
            }

            assertFalse(
                    documentSectionLookup.containsKey(filename),
                    "Duplicate corpus filename: " + filename
            );

            documentSectionLookup.put(filename, sectionNames);
        }

        return documentSectionLookup;
    }

    @Test
    void shouldHaveValidCorpusManifest() {

        GoldenEvaluationDataset dataset =
                datasetLoader.load();

        Map<String, Set<String>> documentSectionLookup =
                buildDocumentSectionLookup(dataset);

        assertEquals(4, documentSectionLookup.size(),
                "Expected four corpus documents");

        int totalSections = documentSectionLookup.values()
                .stream()
                .mapToInt(Set::size)
                .sum();

        assertEquals(24, totalSections,
                "Expected 24 document-section combinations");

        for (Map.Entry<String, Set<String>> entry
                : documentSectionLookup.entrySet()) {

            assertEquals(6, entry.getValue().size(),
                    "Expected six sections: " + entry.getKey());
        }

        System.out.println(
                "Corpus documents validated: "
                        + documentSectionLookup.size()
        );

        System.out.println(
                "Corpus document-section combinations: "
                        + totalSections
        );
    }

    @Test
    void shouldHaveValidExpectedDocumentMappings() {

        GoldenEvaluationDataset dataset =
                datasetLoader.load();

        Map<String, Set<String>> documentSectionLookup =
                buildDocumentSectionLookup(dataset);

        int validatedDocumentCount = 0;

        for (GoldenEvaluationCase testCase : dataset.cases()) {

            String caseId = testCase.id();

            Set<String> uniqueDocuments = new HashSet<>();

            for (ExpectedDocument expectedDocument
                    : testCase.expectedDocuments()) {

                assertNotNull(expectedDocument,
                        "Expected document must not be null: "
                                + caseId);

                String filename = expectedDocument.filename();

                assertNotNull(filename,
                        "Filename must not be null: " + caseId);

                assertTrue(
                        documentSectionLookup.containsKey(filename),
                        "Unknown document: " + caseId
                                + " - " + filename
                );

                assertTrue(uniqueDocuments.add(filename),
                        "Duplicate expected document: " + caseId
                                + " - " + filename);

                Set<String> validSections =
                        documentSectionLookup.get(filename);

                String primarySection =
                        expectedDocument.primarySection();

                assertNotNull(primarySection,
                        "Primary section must not be null: "
                                + caseId);

                assertTrue(validSections.contains(primarySection),
                        "Invalid primary section: " + caseId
                                + " - " + filename
                                + " - " + primarySection);

                List<String> relevantSections =
                        expectedDocument.relevantSections();

                assertNotNull(relevantSections,
                        "Relevant sections must not be null: "
                                + caseId);

                assertFalse(relevantSections.isEmpty(),
                        "Relevant sections must not be empty: "
                                + caseId);

                assertTrue(relevantSections.contains(primarySection),
                        "Primary section missing from relevant sections: "
                                + caseId + " - " + filename);

                Set<String> uniqueSections = new HashSet<>();

                for (String section : relevantSections) {

                    assertTrue(validSections.contains(section),
                            "Invalid relevant section: " + caseId
                                    + " - " + filename
                                    + " - " + section);

                    assertTrue(uniqueSections.add(section),
                            "Duplicate relevant section: " + caseId
                                    + " - " + filename
                                    + " - " + section);
                }

                validatedDocumentCount++;
            }
        }

        assertEquals(49, validatedDocumentCount,
                "Unexpected number of expected document mappings");

        System.out.println(
                "Expected document mappings validated: "
                        + validatedDocumentCount
        );
    }


    @Test
    void shouldHaveValidDatasetMetadata() {

        GoldenEvaluationDataset dataset =
                datasetLoader.load();

        assertAll("Golden dataset metadata",

                () -> assertEquals(
                        "1.1-draft", dataset.version()
                ),

                () -> assertEquals(
                        "2026-12-16", dataset.date()
                ),

                () -> assertEquals(
                        "DRAFT_FOR_REVIEW", dataset.status()
                ),

                () -> assertTrue(
                        dataset.notes() != null
                                && !dataset.notes().isEmpty(),
                        "Dataset notes must not be empty"
                ),

                () -> assertTrue(
                        dataset.limitations() != null
                                && !dataset.limitations().isEmpty(),
                        "Dataset limitations must not be empty"
                ),

                () -> assertTrue(
                        dataset.answerabilityDefinitions() != null
                                && !dataset.answerabilityDefinitions().isEmpty(),
                        "Answerability definitions must not be empty"
                ),

                () -> assertTrue(
                        dataset.hallucinationScoring() != null
                                && !dataset.hallucinationScoring().isEmpty(),
                        "Hallucination scoring rules must not be empty"
                ),

                () -> assertTrue(
                        dataset.factScoring() != null
                                && !dataset.factScoring().isEmpty(),
                        "Fact scoring rules must not be empty"
                )
        );

        System.out.println(
                "Golden dataset metadata validated successfully"
        );
    }

}
