package ru.app.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import ru.app.classification.service.EventScorer;
import ru.app.classification.util.EventScoringRulesLoader;
import ru.app.classification.service.RawItemClassifierCreator;

import java.io.IOException;
import java.io.InputStream;

@Configuration
public class ClassificationConfig {

    private static final String RULES_RESOURCE = "event-scoring.yaml";

    /** Fails the startup if the rules file is missing or malformed, rather than scoring with nothing. */
    @Bean
    public EventScorer eventScorer() throws IOException {
        try (InputStream yaml = new ClassPathResource(RULES_RESOURCE).getInputStream()) {
            return new EventScorer(EventScoringRulesLoader.load(yaml));
        }
    }

    @Bean
    public RawItemClassifierCreator rawItemClassifier(EventScorer eventScorer) {
        return new RawItemClassifierCreator(eventScorer);
    }
}
