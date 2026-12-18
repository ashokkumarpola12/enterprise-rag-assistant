
package com.enterprise.rag.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public class GoldenDatasetLoader {

    private static final String DATASET_PATH =
            "rag-evaluation/golden-dataset-v1-2026-12-16.json";

    private final ObjectMapper objectMapper = new ObjectMapper();

    public GoldenEvaluationDataset load() {

        try (InputStream inputStream = getClass()
                .getClassLoader()
                .getResourceAsStream(DATASET_PATH)) {

            if (inputStream == null) {
                throw new IllegalStateException(
                        "Golden dataset not found: " + DATASET_PATH
                );
            }

            return objectMapper.readValue(
                    inputStream,
                    GoldenEvaluationDataset.class
            );

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to load golden evaluation dataset",
                    e
            );
        }
    }

    public List<GoldenEvaluationCase> loadBySplit(
            EvaluationSplit split
    ) {

        if (split == null) {
            throw new IllegalArgumentException(
                    "Evaluation split must not be null"
            );
        }

        return load().cases().stream()
                .filter(testCase -> testCase.split() == split)
                .toList();
    }
}
