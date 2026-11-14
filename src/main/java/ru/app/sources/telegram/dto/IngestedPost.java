package ru.app.sources.telegram.dto;

import ru.app.persistence.enums.RawItemStatus;

/** A new or changed post together with the status classification gave it. */
public record IngestedPost(TelegramPost post, RawItemStatus status) {
}
