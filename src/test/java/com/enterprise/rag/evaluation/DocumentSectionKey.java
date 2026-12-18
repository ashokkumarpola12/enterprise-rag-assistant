
package com.enterprise.rag.evaluation;

public record DocumentSectionKey(
        String filename,
        String sectionHeading
) {

    public DocumentSectionKey {

        if (filename == null || filename.isBlank()) {
            throw new IllegalArgumentException(
                    "Filename must not be null or blank"
            );
        }

        if (sectionHeading == null || sectionHeading.isBlank()) {
            throw new IllegalArgumentException(
                    "Section heading must not be null or blank"
            );
        }
    }
}
