package com.enterprise.embeddingvectordatabase;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.mockito.Mockito.mockStatic;

class EmbeddingVectorDatabaseApplicationTest {

    @Test
    void shouldStartSpringBootApplication() {

        String[] args = {"--test=argument"};

        try (MockedStatic<SpringApplication> mockedSpringApplication =
                     mockStatic(SpringApplication.class)) {

            EmbeddingVectorDatabaseApplication.main(args);

            mockedSpringApplication.verify(() ->
                    SpringApplication.run(
                            EmbeddingVectorDatabaseApplication.class,
                            args
                    )
            );
        }
    }
}
