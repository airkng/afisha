package ru.app.persistence.enums;

/**
 * What a source publishes, which decides how its items are processed
 * (architecture doc, "Отбор событий, склейка и места").
 */
public enum SourceKind {
    /** A listing where every item is an event (theatre or philharmonic site). No classification needed. */
    AFISHA,
    /** Events mixed with other posts (a venue's or the city's Telegram channel). Items are scored by rules. */
    MIXED_FEED,
    /** Articles about places and food with no date. Not a source of events. */
    EDITORIAL
}
