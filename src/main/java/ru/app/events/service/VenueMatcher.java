package ru.app.events.service;

import ru.app.events.util.Words;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds which known venue a text mentions.
 * <p>
 * An alias is a sequence of word beginnings: "национальн библиотек"
 * matches "в Национальной библиотеке" and "Национальная библиотека".
 * Case, "ё", quotes and other punctuation between the words do not
 * matter. When a text mentions several venues, {@link #find} returns the
 * one mentioned first; of two aliases starting at the same place, the
 * longer one.
 * <p>
 * Built from the aliases on file each time events are assembled, so it
 * is not a Spring bean.
 */
public class VenueMatcher {

    private static final String REST_OF_WORD = "[\\p{L}\\p{N}]*";

    private record Alias(long venueId, Pattern pattern, int length) {
    }

    private final List<Alias> aliases = new ArrayList<>();

    /** @param aliasesByVenueId venue id to the aliases it is recognised by */
    public VenueMatcher(Map<Long, List<String>> aliasesByVenueId) {
        aliasesByVenueId.forEach((venueId, venueAliases) -> {
            for (String alias : venueAliases) {
                List<String> words = Words.of(alias);
                if (words.isEmpty()) {
                    continue;
                }
                StringBuilder regex = new StringBuilder("(?<![\\p{L}\\p{N}])");
                for (int i = 0; i < words.size(); i++) {
                    if (i > 0) {
                        regex.append(' ');
                    }
                    regex.append(Pattern.quote(words.get(i))).append(REST_OF_WORD);
                }
                aliases.add(new Alias(venueId, Pattern.compile(regex.toString()), String.join(" ", words).length()));
            }
        });
    }

    /** Whether the text mentions the given venue anywhere. */
    public boolean mentions(String text, long venueId) {
        String words = Words.joined(text);
        for (Alias alias : aliases) {
            if (alias.venueId() == venueId && alias.pattern().matcher(words).find()) {
                return true;
            }
        }
        return false;
    }

    public Optional<Long> find(String text) {
        String words = Words.joined(text);
        Alias best = null;
        int bestPosition = Integer.MAX_VALUE;

        for (Alias alias : aliases) {
            Matcher matcher = alias.pattern().matcher(words);
            if (!matcher.find()) {
                continue;
            }
            boolean earlier = matcher.start() < bestPosition;
            boolean sameSpotButLonger = matcher.start() == bestPosition && best != null && alias.length() > best.length();
            if (earlier || sameSpotButLonger) {
                best = alias;
                bestPosition = matcher.start();
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.venueId());
    }
}
