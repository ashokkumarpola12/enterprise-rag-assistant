package com.enterprise.rag;

import com.enterprise.rag.retrieval.DocumentGate;
import com.enterprise.rag.retrieval.RetrievalConfig;
import com.enterprise.rag.retrieval.RetrievalReranker;
import com.enterprise.rag.retrieval.RetrievalStrategy;
import com.enterprise.rag.service.RagService;
import com.enterprise.rag.service.SemanticSearchService;
import com.enterprise.rag.service.AnswerGenerationService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class EnterpriseRagAssistantApplicationTests {

    private static final double DELTA = 0.000001;

    @Autowired
    private RagService ragService;

    @Autowired
    private RetrievalReranker retrievalReranker;

    @Autowired
    private DocumentGate documentGate;

    @Autowired
    private SemanticSearchService semanticSearchService;

    @Autowired
    private AnswerGenerationService answerGenerationService;

    @Test
    void contextLoads() {
    }

    @Test
    void shouldCreateRetrievalBeans() {

        assertNotNull(ragService);

        assertNotNull(retrievalReranker);

        assertNotNull(documentGate);

        assertNotNull(semanticSearchService);

        assertNotNull(answerGenerationService);
    }

    @Test
    void shouldInjectRetrievalConfiguration() {

        assertEquals(
                RetrievalStrategy.COMBINED,
                ReflectionTestUtils.getField(
                        ragService,
                        "retrievalStrategy"
                )
        );

        assertEquals(
                10,
                ReflectionTestUtils.getField(
                        ragService,
                        "candidateTopK"
                )
        );

        assertEquals(
                3,
                ReflectionTestUtils.getField(
                        ragService,
                        "finalTopK"
                )
        );

        Double maxDistance = (Double)
                ReflectionTestUtils.getField(
                        ragService,
                        "maxDistance"
                );

        assertNotNull(maxDistance);

        assertEquals(
                0.40,
                maxDistance,
                DELTA
        );
    }

    @Test
    void shouldWireRetrievalDependencies() {

        assertSame(
                semanticSearchService,
                ReflectionTestUtils.getField(
                        ragService,
                        "semanticSearchService"
                )
        );

        assertSame(
                answerGenerationService,
                ReflectionTestUtils.getField(
                        ragService,
                        "answerGenerationService"
                )
        );

        assertSame(
                retrievalReranker,
                ReflectionTestUtils.getField(
                        ragService,
                        "retrievalReranker"
                )
        );

        assertSame(
                documentGate,
                ReflectionTestUtils.getField(
                        retrievalReranker,
                        "documentGate"
                )
        );
    }

    @Test
    void shouldBuildExpectedRetrievalConfig() {

        RetrievalConfig config =
                ReflectionTestUtils.invokeMethod(
                        ragService,
                        "buildRetrievalConfig"
                );

        assertNotNull(config);

        assertEquals(
                RetrievalStrategy.COMBINED,
                config.strategy()
        );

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

        assertEquals(
                RetrievalConfig.defaults(
                        RetrievalStrategy.COMBINED
                ),
                config
        );
    }
}