package ru.app.sources.site.services;

import org.jsoup.nodes.Document;
import ru.app.sources.site.dto.SiteItem;

import java.time.LocalDate;
import java.util.List;

/**
 * Reads the listing of one particular site. Every site needs its own
 * implementation; it is matched to a source by {@link #sourceCode()}.
 */
public interface SiteEventParser {

    /** The {@code code} of the row in the {@code source} table this parser reads. */
    String sourceCode();

    /**
     * The part of the page that holds the listing. Its hash decides whether
     * the page changed since the last visit, so it must not include
     * anything that changes on every request (session tokens, counters).
     *
     * @throws IllegalStateException when the listing is not on the page — the site's markup changed
     */
    String listingHtml(Document page);

    /**
     * @param today the day the page was fetched; sites that print no year
     *              need it to tell which year a month belongs to
     */
    List<SiteItem> parse(Document page, LocalDate today);
}
