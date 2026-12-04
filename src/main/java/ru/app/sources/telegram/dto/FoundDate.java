package ru.app.sources.telegram.dto;

/** A date found in a text, with the character position where it starts. */
public record FoundDate(int position, EventDateRange dates) {
}
