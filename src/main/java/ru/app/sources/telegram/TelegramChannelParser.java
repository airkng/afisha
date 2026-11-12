package ru.app.sources.telegram;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses the HTML from {@link TelegramChannelFetcher} into {@link TelegramPost}s.
 * <p>
 * Relies on the public {@code tgme_widget_message*} class names t.me/s
 * pages have used for years. If Telegram changes markup, a single
 * malformed post is logged and skipped rather than failing the whole
 * channel — see {@link #parse}.
 */
@Component
public class TelegramChannelParser {

    private static final Logger log = LoggerFactory.getLogger(TelegramChannelParser.class);

    private final EventDateExtractor eventDateExtractor;

    public TelegramChannelParser(EventDateExtractor eventDateExtractor) {
        this.eventDateExtractor = eventDateExtractor;
    }

    public List<TelegramPost> parse(String channel, String html) {
        Document doc = Jsoup.parse(html);
        List<TelegramPost> posts = new ArrayList<>();

        for (Element messageEl : doc.select("div.tgme_widget_message[data-post]")) {
            try {
                posts.add(parseOne(channel, messageEl));
            } catch (Exception e) {
                log.warn("Skipping unparseable post in channel {}: {}", channel, e.getMessage());
            }
        }

        log.info("Parsed {} posts from channel {}", posts.size(), channel);
        return posts;
    }

    private TelegramPost parseOne(String channel, Element messageEl) {
        String postId = messageEl.attr("data-post");

        Element textEl = messageEl.selectFirst(".tgme_widget_message_text");
        String text = textEl != null ? textEl.text() : "";

        Element timeEl = messageEl.selectFirst(".tgme_widget_message_date time[datetime]");
        Instant publishedAt = timeEl != null
                ? OffsetDateTime.parse(timeEl.attr("datetime")).toInstant()
                : Instant.EPOCH;

        return new TelegramPost(
                postId,
                channel,
                text,
                publishedAt,
                eventDateExtractor.extract(text, publishedAt),
                "https://t.me/" + postId
        );
    }
}
