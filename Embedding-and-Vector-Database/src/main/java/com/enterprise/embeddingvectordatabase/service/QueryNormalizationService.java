package com.enterprise.embeddingvectordatabase.service;

import org.springframework.stereotype.Service;

@Service
public class QueryNormalizationService {

    public String normalize(String query) {
        if (query == null) {
            return "";
        }

        return query.trim().replaceAll("\\s+", " ");
    }
}