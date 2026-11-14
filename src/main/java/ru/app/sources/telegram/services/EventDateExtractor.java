package ru.app.sources.telegram.services;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

public interface EventDateExtractor {
    int FIRST_DAY_OF_MONTH = 1;
    int LAST_DAY_OF_MONTH = 31;
    int JANUARY = 1;
    int DECEMBER = 12;

    Optional<LocalDate> extract(String text, Instant postedAt);
}
