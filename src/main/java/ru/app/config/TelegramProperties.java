package ru.app.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Bound from application.yaml, which in turn reads the real values
 * from the TELEGRAM_BOT_TOKEN / TELEGRAM_CHAT_ID environment variables.
 * Never hardcode the token here or in application.yaml.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "telegram")
public class TelegramProperties {
    public static final String POST_CHANNEL_PATH = "s/";
    public static final String USER_AGENT_VALUE = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36";

    private String botToken;
    private String chatId;
    private String url;

    /** Public channel usernames (no '@') to poll — see {@code telegram.channels} in application.yaml. */
    private List<String> channels = List.of();

    public static class HtmlConstants {
        public static String MESSAGE_PATH = "div.tgme_widget_message[data-post]";
        public static String DATA_POST = "data-post";
        public static String WIDGET_MESSAGE_TEXT = ".tgme_widget_message_text";
        public static String WIDGET_MESSAGE_DATE_TIME = ".tgme_widget_message_date time[datetime]";
    }
}
