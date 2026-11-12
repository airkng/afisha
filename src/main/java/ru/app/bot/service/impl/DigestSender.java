package ru.app.bot.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import ru.app.bot.service.TelegramSender;
import ru.app.config.TelegramProperties;

/**
 * Step 1 of the architecture doc's checklist: just send text to the
 * configured chat. No long polling, no commands yet — those arrive with
 * the feedback keyboard (telegrambots-longpolling), once there is
 * something worth pushing.
 */
@Component
public class DigestSender implements TelegramSender {

    private static final Logger log = LoggerFactory.getLogger(DigestSender.class);

    private final TelegramClient telegramClient;

    public DigestSender(TelegramProperties properties) {
        this.telegramClient = new OkHttpTelegramClient(properties.getBotToken());
    }

    @Override
    public void send(String text, String chatId) {
        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build();
        try {
            telegramClient.execute(message);
            log.info("Sent Telegram message to chat {} ({} chars)", chatId, text.length());
        } catch (TelegramApiException e) {
            log.error("Failed to send Telegram message to chat {}", chatId, e);
            throw new IllegalStateException("Could not send Telegram message", e);
        }
    }
}
