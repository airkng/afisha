package ru.app.classification;

import ru.app.classification.dto.EventScoringRules;
import ru.app.classification.util.EventScoringRulesLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/** Loads the very rules file the application runs with, so tests check the real dictionary. */
public final class ScoringTestSupport {

    private ScoringTestSupport() {
    }

    public static EventScoringRules productionRules() {
        try (InputStream yaml = ScoringTestSupport.class.getResourceAsStream("/event-scoring.yaml")) {
            if (yaml == null) {
                throw new IllegalStateException("event-scoring.yaml is not on the classpath");
            }
            return EventScoringRulesLoader.load(yaml);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
