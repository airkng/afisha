package ru.app.sources.telegram;

import org.junit.jupiter.api.Test;
import ru.app.config.TelegramProperties;
import ru.app.sources.telegram.dto.TelegramPost;
import ru.app.sources.telegram.services.impl.EventDateResolver;
import ru.app.sources.telegram.services.impl.MonthNameDateExtractor;
import ru.app.sources.telegram.services.impl.NumberDateExtractor;
import ru.app.sources.telegram.services.impl.TextDateExtractor;
import ru.app.sources.telegram.utils.TelegramChannelParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TelegramChannelParserTest {

    private final TelegramChannelParser parser = newParser();

    private static TelegramChannelParser newParser() {
        TelegramProperties properties = new TelegramProperties();
        properties.setUrl("https://t.me/");
        EventDateResolver resolver = new EventDateResolver(
                List.of(new NumberDateExtractor(), new MonthNameDateExtractor(), new TextDateExtractor()));
        return new TelegramChannelParser(properties, resolver);
    }

    @Test
    void parsesPostsFromSampleChannelHtml() {
        String html = readFixture("telegram/sample-channel.html");

        List<TelegramPost> posts = parser.parse("surfcoffeekzn", html);

        assertThat(posts).hasSize(2);

        TelegramPost first = posts.get(0);
        assertThat(first.postId()).isEqualTo("surfcoffeekzn/101");
        assertThat(first.url()).isEqualTo("https://t.me/surfcoffeekzn/101");
        assertThat(first.text()).contains("дегустации кофе");
        // explicit "15.11" — NumberDateExtractor wins.
        assertThat(first.eventDate()).contains(LocalDate.of(2026, 11, 15));

        TelegramPost second = posts.get(1);
        assertThat(second.postId()).isEqualTo("surfcoffeekzn/102");
        // no explicit date, but TextDateExtractor now resolves "в субботу"
        // relative to the post's own publish date (2026-11-11, a Wednesday).
        assertThat(second.eventDate()).contains(LocalDate.of(2026, 11, 14));
    }

    @Test
    void returnsEmptyListForHtmlWithNoPosts() {
        List<TelegramPost> posts = parser.parse("empty-channel", "<html><body></body></html>");

        assertThat(posts).isEmpty();
    }

    private String readFixture(String classpathPath) {
        try {
            Path path = Path.of(getClass().getClassLoader().getResource(classpathPath).toURI());
            return Files.readString(path);
        } catch (IOException | java.net.URISyntaxException e) {
            throw new UncheckedIOException("Could not read fixture " + classpathPath, new IOException(e));
        }
    }
}
