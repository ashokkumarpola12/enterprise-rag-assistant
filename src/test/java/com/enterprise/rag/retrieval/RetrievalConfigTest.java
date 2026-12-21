package com.enterprise.rag.retrieval;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class RetrievalConfigTest {

    private static final double DELTA = 0.000001;

    @ParameterizedTest
    @EnumSource(RetrievalStrategy.class)
    void shouldCreateDefaultConfigurationForEveryStrategy(
            RetrievalStrategy strategy) {

        RetrievalConfig config =
                RetrievalConfig.defaults(strategy);

        assertEquals(strategy, config.strategy());

        assertEquals(10, config.candidateK());

        assertEquals(3, config.finalK());

        assertEquals(
                0.40,
                config.maxDistance(),
                DELTA
        );

        assertEquals(
                0.30,
                config.documentWeight(),
                DELTA
        );

        assertEquals(
                1.0,
                config.sectionWeight(),
                DELTA
        );

        assertEquals(
                RetrievalConfig.GateConfig.defaults(),
                config.gateConfig()
        );
    }

    @Test
    void shouldRejectNullStrategy() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig(
                        null,
                        10,
                        3,
                        0.40,
                        0.30,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10})
    void shouldRejectInvalidCandidateK(int candidateK) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        candidateK,
                        3,
                        0.40,
                        0.30,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 11})
    void shouldRejectInvalidFinalK(int finalK) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        finalK,
                        0.40,
                        0.30,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                )
        );
    }

    @ParameterizedTest
    @ValueSource(doubles = {
            -0.01,
            2.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidMaxDistance(double maxDistance) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        3,
                        maxDistance,
                        0.30,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                )
        );
    }

    @ParameterizedTest
    @ValueSource(doubles = {
            -0.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidDocumentWeight(
            double documentWeight) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        3,
                        0.40,
                        documentWeight,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                )
        );
    }

    @ParameterizedTest
    @ValueSource(doubles = {
            -0.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidSectionWeight(
            double sectionWeight) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        3,
                        0.40,
                        0.30,
                        sectionWeight,
                        RetrievalConfig.GateConfig.defaults()
                )
        );
    }

    @Test
    void shouldRejectNullGateConfiguration() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        3,
                        0.40,
                        0.30,
                        1.0,
                        null
                )
        );
    }

    @Test
    void shouldAcceptMinimumCandidateAndFinalK() {

        RetrievalConfig config =
                new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        1,
                        1,
                        0.40,
                        0.30,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                );

        assertEquals(1, config.candidateK());

        assertEquals(1, config.finalK());
    }

    @Test
    void shouldAcceptFinalKEqualToCandidateK() {

        RetrievalConfig config =
                new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        10,
                        0.40,
                        0.30,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                );

        assertEquals(10, config.candidateK());

        assertEquals(10, config.finalK());
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, 2.0})
    void shouldAcceptMaxDistanceBoundaryValues(
            double maxDistance) {

        RetrievalConfig config =
                new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        3,
                        maxDistance,
                        0.30,
                        1.0,
                        RetrievalConfig.GateConfig.defaults()
                );

        assertEquals(
                maxDistance,
                config.maxDistance(),
                DELTA
        );
    }

    @Test
    void shouldAcceptZeroScoringWeights() {

        RetrievalConfig config =
                new RetrievalConfig(
                        RetrievalStrategy.COMBINED,
                        10,
                        3,
                        0.40,
                        0.0,
                        0.0,
                        RetrievalConfig.GateConfig.defaults()
                );

        assertEquals(
                0.0,
                config.documentWeight(),
                DELTA
        );

        assertEquals(
                0.0,
                config.sectionWeight(),
                DELTA
        );
    }
    @Test
    void shouldCreateDefaultGateConfiguration() {

        RetrievalConfig.GateConfig config =
                RetrievalConfig.GateConfig.defaults();

        assertEquals(2, config.maxDocuments());

        assertEquals(
                0.05,
                config.challengerMaxDistanceGap(),
                DELTA
        );

        assertEquals(
                0.10,
                config.rescueMaxDistanceGap(),
                DELTA
        );

        assertEquals(
                0.20,
                config.rescueMinSectionBoost(),
                DELTA
        );

        assertEquals(
                0.05,
                config.rescueMaxFinalScoreGap(),
                DELTA
        );
    }
    @ParameterizedTest
    @ValueSource(ints = {0, -1, 3})
    void shouldRejectInvalidMaximumDocuments(
            int maxDocuments) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig.GateConfig(
                        maxDocuments,
                        0.05,
                        0.10,
                        0.20,
                        0.05
                )
        );
    }
    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void shouldAcceptValidMaximumDocuments(
            int maxDocuments) {

        RetrievalConfig.GateConfig config =
                new RetrievalConfig.GateConfig(
                        maxDocuments,
                        0.05,
                        0.10,
                        0.20,
                        0.05
                );

        assertEquals(
                maxDocuments,
                config.maxDocuments()
        );
    }
    @ParameterizedTest
    @ValueSource(doubles = {
            -0.01,
            2.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidChallengerDistanceGap(
            double challengerGap) {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new RetrievalConfig.GateConfig(
                                2,
                                challengerGap,
                                0.10,
                                0.20,
                                0.05
                        )
                );

        assertEquals(
                "Challenger maximum distance gap must be between 0.0 and 2.0",
                exception.getMessage()
        );
    }
    @ParameterizedTest
    @ValueSource(doubles = {
            -0.01,
            2.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidRescueDistanceGap(
            double rescueGap) {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new RetrievalConfig.GateConfig(
                                2,
                                0.05,
                                rescueGap,
                                0.20,
                                0.05
                        )
                );

        assertEquals(
                "Rescue maximum distance gap must be between 0.0 and 2.0",
                exception.getMessage()
        );
    }
    @Test
    void shouldRejectRescueGapSmallerThanChallengerGap() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> new RetrievalConfig.GateConfig(
                                2,
                                0.10,
                                0.05,
                                0.20,
                                0.05
                        )
                );

        assertEquals(
                "Rescue distance gap must not be smaller "
                        + "than challenger distance gap",
                exception.getMessage()
        );
    }
    @ParameterizedTest
    @ValueSource(doubles = {
            -0.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidRescueMinimumSectionBoost(
            double sectionBoost) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig.GateConfig(
                        2,
                        0.05,
                        0.10,
                        sectionBoost,
                        0.05
                )
        );
    }
    @ParameterizedTest
    @ValueSource(doubles = {
            -0.01,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY
    })
    void shouldRejectInvalidRescueMaximumFinalScoreGap(
            double finalScoreGap) {

        assertThrows(
                IllegalArgumentException.class,
                () -> new RetrievalConfig.GateConfig(
                        2,
                        0.05,
                        0.10,
                        0.20,
                        finalScoreGap
                )
        );
    }
    @Test
    void shouldAcceptMinimumGateConfigurationBoundaries() {

        RetrievalConfig.GateConfig config =
                new RetrievalConfig.GateConfig(
                        1,
                        0.0,
                        0.0,
                        0.0,
                        0.0
                );

        assertEquals(1, config.maxDocuments());

        assertEquals(
                0.0,
                config.challengerMaxDistanceGap(),
                DELTA
        );

        assertEquals(
                0.0,
                config.rescueMaxDistanceGap(),
                DELTA
        );

        assertEquals(
                0.0,
                config.rescueMinSectionBoost(),
                DELTA
        );

        assertEquals(
                0.0,
                config.rescueMaxFinalScoreGap(),
                DELTA
        );
    }
    @Test
    void shouldAcceptMaximumDistanceGapBoundaries() {

        RetrievalConfig.GateConfig config =
                new RetrievalConfig.GateConfig(
                        2,
                        2.0,
                        2.0,
                        0.20,
                        0.05
                );

        assertEquals(
                2.0,
                config.challengerMaxDistanceGap(),
                DELTA
        );

        assertEquals(
                2.0,
                config.rescueMaxDistanceGap(),
                DELTA
        );
    }
    @Test
    void shouldAcceptEqualChallengerAndRescueDistanceGaps() {

        RetrievalConfig.GateConfig config =
                new RetrievalConfig.GateConfig(
                        2,
                        0.05,
                        0.05,
                        0.20,
                        0.05
                );

        assertEquals(
                config.challengerMaxDistanceGap(),
                config.rescueMaxDistanceGap(),
                DELTA
        );
    }
}