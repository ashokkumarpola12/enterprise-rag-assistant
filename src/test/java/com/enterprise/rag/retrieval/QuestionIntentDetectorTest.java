
package com.enterprise.rag.retrieval;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestionIntentDetectorTest {

    private final QuestionIntentDetector detector =
            new QuestionIntentDetector();

    @ParameterizedTest
    @CsvSource(value = {
        "Checkout is timing out and p95 latency is over 2 seconds. What should I check first?|DIAGNOSIS",
        "How do I tell whether payment timeouts are caused by the database connection pool?|DIAGNOSIS",
        "Users get invalid token right after logging in. What is the most likely cause?|LIKELY_CAUSES",
        "After a signing-key rotation, some Auth Service instances reject tokens and others do not. What do I do?|RESOLUTION",
        "Reports show stale data and recent records are missing from the read replica. How do I diagnose it?|DIAGNOSIS",
        "Replication lag keeps climbing during a bulk load. What is the safe fix?|RESOLUTION",
        "After a deployment, pods are in CrashLoopBackOff and the service returns 503. What do I check first?|DIAGNOSIS",
        "A pod was OOMKilled after a deployment. How do I fix the memory sizing?|RESOLUTION",
        "I cannot find the cause of a CrashLoopBackOff within 15 minutes. What should I do?|RESOLUTION",
        "What should I monitor to catch payment latency problems before customers notice?|PREVENTION"
    }, delimiter = '|')
    void shouldDetectIntentForExistingQuestions(
            String question,
            QuestionIntent expectedIntent) {

        assertEquals(expectedIntent, detector.detect(question));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "How do I troubleshoot Kafka consumer lag?|DIAGNOSIS",
        "Why is Redis consuming too much memory?|LIKELY_CAUSES",
        "How do I fix a failed database migration?|RESOLUTION",
        "How do I prevent duplicate Kafka messages?|PREVENTION",
        "How do I verify that the service has recovered?|VERIFICATION",
        "What are the signs of connection pool exhaustion?|SYMPTOMS",
        "Tell me about the authentication service|GENERAL"
    }, delimiter = '|')
    void shouldDetectIntentForUnseenQuestions(
            String question,
            QuestionIntent expectedIntent) {

        assertEquals(expectedIntent, detector.detect(question));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t", "\n"})
    void shouldReturnGeneralForInvalidQuestions(
            String question) {

        assertEquals(
                QuestionIntent.GENERAL,
                detector.detect(question)
        );
    }

    @Test
    void shouldHandleUppercaseQuestions() {

        assertEquals(
                QuestionIntent.DIAGNOSIS,
                detector.detect("HOW DO I DIAGNOSE REPLICATION LAG?")
        );
    }

    @Test
    void shouldPrioritizeResolutionOverRootCause() {

        assertEquals(
                QuestionIntent.RESOLUTION,
                detector.detect(
                    "I cannot identify the root cause. What should I do?"
                )
        );
    }

    @Test
    void shouldReturnGeneralForAmbiguousQuestion() {

        assertEquals(
                QuestionIntent.GENERAL,
                detector.detect(
                    "Is the JWT key rotation issue still occurring?"
                )
        );
    }
}
