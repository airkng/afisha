package ru.app.bot.service;

public interface TelegramSender {
    void send(String text, String chatId);
}
