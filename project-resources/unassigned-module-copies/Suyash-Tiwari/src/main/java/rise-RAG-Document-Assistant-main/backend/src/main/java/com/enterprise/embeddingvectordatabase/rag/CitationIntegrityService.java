package com.enterprise.embeddingvectordatabase.rag;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class CitationIntegrityService {

    private static final Pattern VALID_CITATION =
            Pattern.compile("\\[S([1-9][0-9]*)\\]");

    private static final Pattern BRACKETED_TOKEN =
            Pattern.compile("\\[([^\\]\\r\\n]{1,40})\\]");

    public CitationIntegrity validate(
            String answer,
            List<String> availableSourceIds) {

        String safeAnswer = answer == null ? "" : answer;

        Set<String> available = availableSourceIds == null
                ? Set.of()
                : new LinkedHashSet<>(availableSourceIds);

        Set<String> cited = new LinkedHashSet<>();
        Set<String> unknown = new LinkedHashSet<>();
        Set<String> malformed = new LinkedHashSet<>();

        Matcher validMatcher = VALID_CITATION.matcher(safeAnswer);
        int citationCount = 0;

        while (validMatcher.find()) {
            citationCount++;

            String sourceId = "S" + validMatcher.group(1);

            if (available.contains(sourceId)) {
                cited.add(sourceId);
            } else {
                unknown.add(sourceId);
            }
        }

        Matcher tokenMatcher = BRACKETED_TOKEN.matcher(safeAnswer);

        while (tokenMatcher.find()) {
            String token = tokenMatcher.group();
            String content = tokenMatcher.group(1);

            if (content.startsWith("S")
                    && !VALID_CITATION.matcher(token).matches()) {
                malformed.add(token);
            }
        }

        String status;

        if (!malformed.isEmpty() && !unknown.isEmpty()) {
            status = "INVALID_CITATIONS";
        } else if (!malformed.isEmpty()) {
            status = "MALFORMED_CITATION";
        } else if (!unknown.isEmpty()) {
            status = "UNKNOWN_SOURCE";
        } else if (citationCount == 0) {
            status = "MISSING_CITATIONS";
        } else {
            status = "VALID";
        }

        return new CitationIntegrity(
                status,
                citationCount,
                new ArrayList<>(cited),
                new ArrayList<>(unknown),
                new ArrayList<>(malformed)
        );
    }
}
