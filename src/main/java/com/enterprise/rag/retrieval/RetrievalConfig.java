package com.enterprise.rag.retrieval;

public record RetrievalConfig(

        RetrievalStrategy strategy,
        int candidateK,
        int finalK,
        double maxDistance,
        double documentWeight,
        double sectionWeight,
        GateConfig gateConfig

) {

    public RetrievalConfig {

        if (strategy == null) {
            throw new IllegalArgumentException(
                    "Retrieval strategy must not be null"
            );
        }

        if (candidateK <= 0) {
            throw new IllegalArgumentException(
                    "Candidate K must be greater than zero"
            );
        }

        if (finalK <= 0 || finalK > candidateK) {
            throw new IllegalArgumentException(
                    "Final K must be between 1 and candidate K"
            );
        }

        if (!Double.isFinite(maxDistance)
                || maxDistance < 0.0
                || maxDistance > 2.0) {
            throw new IllegalArgumentException(
                    "Max distance must be between 0.0 and 2.0"
            );
        }

        if (!Double.isFinite(documentWeight)
                || documentWeight < 0.0) {
            throw new IllegalArgumentException(
                    "Document weight must be finite and non-negative"
            );
        }

        if (!Double.isFinite(sectionWeight)
                || sectionWeight < 0.0) {
            throw new IllegalArgumentException(
                    "Section weight must be finite and non-negative"
            );
        }

        if (gateConfig == null) {
            throw new IllegalArgumentException(
                    "Gate configuration must not be null"
            );
        }
    }

    public static RetrievalConfig defaults(
            RetrievalStrategy strategy) {

        return new RetrievalConfig(
                strategy,
                10,
                3,
                0.40,
                0.30,
                1.0,
                GateConfig.defaults()
        );
    }

    public record GateConfig(

            int maxDocuments,
            double challengerMaxDistanceGap,
            double rescueMaxDistanceGap,
            double rescueMinSectionBoost,
            double rescueMaxFinalScoreGap

    ) {

        public GateConfig {

            if (maxDocuments < 1 || maxDocuments > 2) {
                throw new IllegalArgumentException(
                        "Maximum documents must be between 1 and 2"
                );
            }

            validateRange(
                    challengerMaxDistanceGap,
                    0.0, 2.0,
                    "Challenger maximum distance gap"
            );

            validateRange(
                    rescueMaxDistanceGap,
                    0.0, 2.0,
                    "Rescue maximum distance gap"
            );

            if (rescueMaxDistanceGap < challengerMaxDistanceGap) {
                throw new IllegalArgumentException(
                        "Rescue distance gap must not be smaller "
                                + "than challenger distance gap"
                );
            }

            validateNonNegative(
                    rescueMinSectionBoost,
                    "Rescue minimum section boost"
            );

            validateNonNegative(
                    rescueMaxFinalScoreGap,
                    "Rescue maximum final score gap"
            );
        }

        private static void validateRange(
                double value,
                double min,
                double max,
                String name) {

            if (!Double.isFinite(value)
                    || value < min
                    || value > max) {

                throw new IllegalArgumentException(
                        name + " must be between " + min + " and " + max
                );
            }
        }

        private static void validateNonNegative(
                double value,
                String name) {

            if (!Double.isFinite(value) || value < 0.0) {

                throw new IllegalArgumentException(
                        name + " must be finite and non-negative"
                );
            }
        }

        public static GateConfig defaults() {

            return new GateConfig(
                    2,
                    0.05,
                    0.10,
                    0.20,
                    0.05
            );
        }
    }
}