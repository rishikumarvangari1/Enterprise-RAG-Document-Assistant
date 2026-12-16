package com.enterprise.embeddingvectordatabase.rag;

import java.util.List;

public record CitationIntegrity(
        String status,
        int citationCount,
        List<String> citedSourceIds,
        List<String> unknownSourceIds,
        List<String> malformedCitationTokens
) {
    public CitationIntegrity {
        citedSourceIds = citedSourceIds == null
                ? List.of()
                : List.copyOf(citedSourceIds);

        unknownSourceIds = unknownSourceIds == null
                ? List.of()
                : List.copyOf(unknownSourceIds);

        malformedCitationTokens = malformedCitationTokens == null
                ? List.of()
                : List.copyOf(malformedCitationTokens);
    }

    public boolean isValid() {
        return "VALID".equals(status);
    }
}
