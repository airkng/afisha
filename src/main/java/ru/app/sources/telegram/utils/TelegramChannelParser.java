package ru.app.sources.telegram.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;
import ru.app.config.TelegramProperties;
import ru.app.sources.telegram.dto.EventDateRange;
import ru.app.sources.telegram.dto.TelegramPost;
import ru.app.sources.telegram.services.EventDateExtractor;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static ru.app.config.TelegramProperties.HtmlConstants.*;

/**
 * Parses the HTML from {@link TelegramChannelFetcher} into {@link TelegramPost}s.
 * <p>
 * Relies on the public {@code tgme_widget_message*} class names t.me/s
 * pages have used for years. If Telegram changes markup, a single
 * malformed post is logged and skipped rather than failing the whole
 * channel — see {@link #parse}.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class TelegramChannelParser {
    private static final String DATETIME_ATTR_NAME = "datetime";

    private final TelegramProperties telegramProperties;
    private final List<EventDateExtractor> eventDateExtractors;

    public List<TelegramPost> parse(String channel, String html) {
        Document doc = Jsoup.parse(html);

        List<TelegramPost> posts = new ArrayList<>();

        for (Element messageEl : doc.select(MESSAGE_PATH)) {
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
        var postId = messageEl.attr(DATA_POST);

        var textEl = messageEl.selectFirst(WIDGET_MESSAGE_TEXT);
        var text = textEl != null ? textEl.text() : "";

        var timeEl = messageEl.selectFirst(WIDGET_MESSAGE_DATE_TIME);
        Instant publishedAt = timeEl != null
                ? OffsetDateTime.parse(timeEl.attr(DATETIME_ATTR_NAME)).toInstant()
                : Instant.EPOCH;

        Optional<EventDateRange> eventDates = Optional.empty();
        for (EventDateExtractor eventDateExtractor : eventDateExtractors) {
            eventDates = eventDateExtractor.extractRange(text, publishedAt);
            if (eventDates.isPresent()) {
                break;
            }
        }

        return new TelegramPost(
                postId,
                channel,
                text,
                publishedAt,
                eventDates.map(EventDateRange::from),
                eventDates.map(EventDateRange::to),
                telegramProperties.getUrl() + postId
        );
    }
}
