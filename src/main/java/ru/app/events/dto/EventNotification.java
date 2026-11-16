package ru.app.events.dto;

/** A message about one event that has not been sent yet. */
public record EventNotification(Long eventId, String message) {
}
