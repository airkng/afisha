package ru.app.events.util;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import ru.app.events.dto.VenueDefinition;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads the venue dictionary from YAML. Free of Spring, so the real file can be loaded in a plain unit test. */
public final class VenueDictionaryLoader {

    private VenueDictionaryLoader() {
    }

    public static List<VenueDefinition> load(InputStream yaml) {
        Map<String, Object> root = new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
        if (root == null) {
            throw new IllegalArgumentException("Venue dictionary file is empty");
        }

        List<VenueDefinition> venues = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (Object item : list(root, "venues")) {
            if (!(item instanceof Map<?, ?> venue)) {
                throw new IllegalArgumentException("Each entry of 'venues' must be a mapping, got: " + item);
            }
            String code = requiredString(venue, "code");
            if (!codes.add(code)) {
                throw new IllegalArgumentException("Venue code '%s' is used more than once".formatted(code));
            }
            Object address = venue.get("address");
            venues.add(new VenueDefinition(
                    code,
                    requiredString(venue, "name"),
                    address == null ? null : String.valueOf(address),
                    strings(venue, "aliases"),
                    strings(venue, "default-for")));
        }
        return venues;
    }

    private static String requiredString(Map<?, ?> map, String key) {
        if (map.get(key) instanceof String value && !value.isBlank()) {
            return value;
        }
        throw new IllegalArgumentException("'%s' must be a non-empty string, got: %s".formatted(key, map.get(key)));
    }

    private static List<?> list(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return list;
        }
        throw new IllegalArgumentException("'%s' must be a list, got: %s".formatted(key, value));
    }

    private static List<String> strings(Map<?, ?> map, String key) {
        List<String> result = new ArrayList<>();
        for (Object item : list(map, key)) {
            result.add(String.valueOf(item));
        }
        return result;
    }
}
