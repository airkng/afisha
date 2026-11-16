package ru.app.events;

import org.junit.jupiter.api.Test;
import ru.app.events.dto.VenueDefinition;
import ru.app.events.util.VenueDictionaryLoader;
import ru.app.events.util.Words;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Checks the very venues.yaml the application runs with. */
class VenueDictionaryTest {

    @Test
    void productionDictionaryLoadsAndEveryVenueHasANameAndAnAlias() {
        List<VenueDefinition> venues = productionDictionary();

        assertThat(venues.isEmpty()).isFalse();
        for (VenueDefinition venue : venues) {
            assertThat(venue.name().isBlank()).as(venue.code() + " has a name").isFalse();
            assertThat(venue.aliases().isEmpty()).as(venue.code() + " has aliases").isFalse();
        }
    }

    @Test
    void noAliasBelongsToTwoVenues() {
        // The database keeps aliases unique; a repeated one would silently move to the venue listed last.
        Set<String> seen = new HashSet<>();
        for (VenueDefinition venue : productionDictionary()) {
            for (String alias : venue.aliases()) {
                assertThat(seen.add(Words.joined(alias))).as("alias '" + alias + "' is used once").isTrue();
            }
        }
    }

    @Test
    void repeatedVenueCodeIsRejected() {
        String yaml = """
                venues:
                  - code: bar
                    name: Бар
                  - code: bar
                    name: Другой бар
                """;

        assertThatThrownBy(() -> VenueDictionaryLoader.load(new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bar");
    }

    private List<VenueDefinition> productionDictionary() {
        try (InputStream yaml = getClass().getResourceAsStream("/venues.yaml")) {
            if (yaml == null) {
                throw new IllegalStateException("venues.yaml is not on the classpath");
            }
            return VenueDictionaryLoader.load(yaml);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
