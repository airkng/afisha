package ru.app.sources.telegram.services.impl;

import org.springframework.stereotype.Component;
import ru.app.sources.telegram.dto.EventDateRange;
import ru.app.sources.telegram.dto.FoundDate;
import ru.app.sources.telegram.services.EventDateExtractor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Picks the event date of a post out of everything the extractors find.
 * <ol>
 *   <li>Dates written outright (numbers, a month name) compete by position:
 *       the one mentioned first wins, whichever extractor read it. An
 *       announcement names its own date before the small print ("Дата
 *       розыгрыша: 27.11" at the end of a post about a festival on "5 и 6
 *       декабря").</li>
 *   <li>A relative phrase ("в субботу") is a guess and is used only when
 *       no date is written outright.</li>
 * </ol>
 * On a tie in position the extractor listed earlier (by {@code @Order}) wins.
 */
@Component
public class EventDateResolver {

    private final List<EventDateExtractor> extractors;

    /** @param extractors in priority order — Spring injects them sorted by {@code @Order} */
    public EventDateResolver(List<EventDateExtractor> extractors) {
        this.extractors = List.copyOf(extractors);
    }

    public Optional<EventDateRange> resolve(String text, Instant postedAt) {
        FoundDate earliest = null;
        for (EventDateExtractor extractor : extractors) {
            if (!extractor.readsExplicitDates()) {
                continue;
            }
            Optional<FoundDate> found = extractor.findFirst(text, postedAt);
            if (found.isPresent() && (earliest == null || found.get().position() < earliest.position())) {
                earliest = found.get();
            }
        }
        if (earliest != null) {
            return Optional.of(earliest.dates());
        }

        for (EventDateExtractor extractor : extractors) {
            if (extractor.readsExplicitDates()) {
                continue;
            }
            Optional<EventDateRange> guessed = extractor.extractRange(text, postedAt);
            if (guessed.isPresent()) {
                return guessed;
            }
        }
        return Optional.empty();
    }
}
