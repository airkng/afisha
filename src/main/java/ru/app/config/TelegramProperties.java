package ru.app.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bound from application.yaml, which in turn reads the real values
 * from the TELEGRAM_BOT_TOKEN / TELEGRAM_CHAT_ID environment variables.
 * Never hardcode the token here or in application.yaml.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "telegram")
public class
TelegramProperties {

    private String botToken;
    private String chatId;

}
