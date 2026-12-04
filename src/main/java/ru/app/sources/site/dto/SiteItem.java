package ru.app.sources.site.dto;

import java.time.LocalDate;

/**
 * One entry of a site's listing: a performance on a given day.
 *
 * @param externalId stable within the site, e.g. the show's id plus the date — the dedup key in {@code raw_item}
 * @param title      the name of the show as the site prints it
 * @param text       everything else worth showing in a message (author, genre, stage, age rating)
 * @param url        the entry's own page
 */
public record SiteItem(String externalId, String title, String text, String url, LocalDate date) {
}
