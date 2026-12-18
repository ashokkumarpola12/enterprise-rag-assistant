
package com.enterprise.rag.evaluation;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DocumentSectionKeyTest {

    @Test
    void shouldMatchSameDocumentAndSection() {

        DocumentSectionKey first = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey second = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void shouldNotMatchDifferentDocumentsWithSameSection() {

        DocumentSectionKey postgres = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey auth = new DocumentSectionKey(
                "02-auth-login-failures.md",
                "Diagnosis"
        );

        assertNotEquals(postgres, auth);
    }

    @Test
    void shouldNotMatchDifferentSectionsOfSameDocument() {

        DocumentSectionKey diagnosis = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey resolution = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Resolution"
        );

        assertNotEquals(diagnosis, resolution);
    }

    @Test
    void shouldDeduplicateIdenticalDocumentSectionKeys() {

        Set<DocumentSectionKey> keys = new HashSet<>();

        keys.add(new DocumentSectionKey(
                "04-aks-crashloopbackoff.md",
                "Resolution"
        ));

        keys.add(new DocumentSectionKey(
                "04-aks-crashloopbackoff.md",
                "Resolution"
        ));

        assertEquals(1, keys.size());
    }

    @Test
    void shouldRejectNullFilename() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DocumentSectionKey(
                        null, "Diagnosis"
                )
        );
    }

    @Test
    void shouldRejectBlankFilename() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DocumentSectionKey(
                        "   ", "Diagnosis"
                )
        );
    }

    @Test
    void shouldRejectNullSectionHeading() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DocumentSectionKey(
                        "03-postgres-replication-lag.md",
                        null
                )
        );
    }

    @Test
    void shouldRejectBlankSectionHeading() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new DocumentSectionKey(
                        "03-postgres-replication-lag.md",
                        "   "
                )
        );
    }

    @Test
    void shouldUseCaseSensitiveMatching() {

        DocumentSectionKey first = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "Diagnosis"
        );

        DocumentSectionKey second = new DocumentSectionKey(
                "03-postgres-replication-lag.md",
                "diagnosis"
        );

        assertNotEquals(first, second);
    }
}
