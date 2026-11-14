package ru.app.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import ru.app.bot.service.TelegramSender;
import ru.app.config.TelegramProperties;
import ru.app.sources.telegram.dto.TelegramPost;
import ru.app.sources.telegram.utils.TelegramChannelFetcher;
import ru.app.sources.telegram.utils.TelegramChannelParser;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Temporary manual-verification step: on startup, fetches every channel in
 * {@code telegram.channels}, parses its recent posts and pushes each one to
 * the configured chat so you can eyeball what the parser + date extractors
 * actually produce on real channels, before building persistence/dedup on
 * top of them.
 * <p>
 * Active only on the "local" profile. Delete this class (or just its
 * {@code @Profile}) once channel polling moves to a real scheduler backed
 * by the database — otherwise it re-pushes the same recent posts on every
 * restart.
 */
@Component
@Profile("local")
@RequiredArgsConstructor
@Slf4j
public class ChannelDigestVerificationRunner implements CommandLineRunner {

    private static final int MAX_POSTS_PER_CHANNEL = 5;
    private static final long DELAY_BETWEEN_MESSAGES_MS = 400;

    private final TelegramChannelFetcher fetcher;
    private final TelegramChannelParser parser;
    private final TelegramSender telegramSender;
    private final TelegramProperties telegramProperties;

    @Override
    public void run(String... args) throws InterruptedException {
        List<String> channels = telegramProperties.getChannels();
        if (channels == null || channels.isEmpty()) {
            log.warn("telegram.channels is empty — nothing to verify");
            return;
        }

        for (String channel : channels) {
            verifyChannel(channel);
        }
    }

    private void verifyChannel(String channel) throws InterruptedException {
        String html = fetcher.fetchHtml(channel);
        List<TelegramPost> posts = parser.parse(channel, html);

        List<TelegramPost> recent = posts.stream()
                .sorted(Comparator.comparing(TelegramPost::publishedAt).reversed())
                .limit(MAX_POSTS_PER_CHANNEL)
                .toList();

        log.info("Pushing {} of {} posts from {} for manual verification", recent.size(), posts.size(), channel);

        for (TelegramPost post : recent) {
            telegramSender.send(toMessage(post), telegramProperties.getChatId());
            Thread.sleep(DELAY_BETWEEN_MESSAGES_MS);
        }
    }

    private String toMessage(TelegramPost post) {
        String date = post.eventDate().map(LocalDate::toString).orElse("дата не распознана");
        return "🗓 " + date + "\n\n" + post.text() + "\n\n" + post.url();
    }
}
