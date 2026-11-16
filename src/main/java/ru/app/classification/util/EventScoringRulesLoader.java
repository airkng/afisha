package ru.app.classification.util;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import ru.app.classification.dto.EventSignalGroup;
import ru.app.classification.dto.EventScoringRules;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads {@link EventScoringRules} from YAML. Kept free of Spring so the
 * very same file the application uses can be loaded in a plain unit test.
 */
public final class EventScoringRulesLoader {

    private EventScoringRulesLoader() {
    }

    public static EventScoringRules load(InputStream yaml) {
        Map<String, Object> root = new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
        if (root == null) {
            throw new IllegalArgumentException("Event scoring rules file is empty");
        }

        List<EventSignalGroup> groups = new ArrayList<>();
        for (Object item : list(root, "groups")) {
            Map<String, Object> group = asMap(item);
            groups.add(EventSignalGroup.of(
                    string(group, "name"),
                    integer(group, "weight"),
                    strings(group, "stems"),
                    strings(group, "regexes")));
        }

        return new EventScoringRules(
                integer(root, "event-date-weight"),
                integer(root, "event-threshold"),
                integer(root, "not-event-threshold"),
                groups);
    }

    private static int integer(Map<String, Object> map, String key) {
        if (map.get(key) instanceof Integer value) {
            return value;
        }
        throw new IllegalArgumentException("'%s' must be an integer, got: %s".formatted(key, map.get(key)));
    }

    private static String string(Map<String, Object> map, String key) {
        if (map.get(key) instanceof String value && !value.isBlank()) {
            return value;
        }
        throw new IllegalArgumentException("'%s' must be a non-empty string, got: %s".formatted(key, map.get(key)));
    }

    private static List<?> list(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return list;
        }
        throw new IllegalArgumentException("'%s' must be a list, got: %s".formatted(key, value));
    }

    private static List<String> strings(Map<String, Object> map, String key) {
        List<String> result = new ArrayList<>();
        for (Object item : list(map, key)) {
            result.add(String.valueOf(item));
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object item) {
        if (item instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new IllegalArgumentException("Each entry of 'groups' must be a mapping, got: " + item);
    }
}
