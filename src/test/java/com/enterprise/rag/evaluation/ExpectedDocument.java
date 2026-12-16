
package com.enterprise.rag.evaluation;

import java.util.List;

public record ExpectedDocument(
        String filename,
        String primarySection,
        List<String> relevantSections
) {
}
