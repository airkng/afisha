package ru.app.events.dto;

import java.util.List;

/**
 * One venue as written in {@code venues.yaml}.
 *
 * @param code              stable key of the venue; renaming a venue keeps its code
 * @param aliases           spellings the venue is recognised by in a text, see {@code VenueMatcher}
 * @param defaultForSources codes of the sources whose items take place here unless the text names another venue
 */
public record VenueDefinition(String code, String name, String address, List<String> aliases,
                              List<String> defaultForSources) {

    public VenueDefinition {
        aliases = List.copyOf(aliases);
        defaultForSources = List.copyOf(defaultForSources);
    }
}
