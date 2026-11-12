package ru.app.bot;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import ru.app.bot.service.impl.DigestSender;
import ru.app.config.TelegramProperties;

/**
 * Temporary: sends one hardcoded message on startup so you can confirm the
 * token + chat_id wiring works end to end, per step 1 of the checklist.
 * Delete this class once the scheduler (step 4+) sends real digests instead.
 */
@Component
@RequiredArgsConstructor
public class TestDigestRunner implements CommandLineRunner {

    private final DigestSender digestSender;
    private final TelegramProperties props;


    @Override
    public void run(String... args) {
        digestSender.send("Привет! Это тестовое сообщение от event-aggregator — бот подключён и шлёт сообщения.", props.getChatId());
        System.out.println("Test message sent.");
    }
}
