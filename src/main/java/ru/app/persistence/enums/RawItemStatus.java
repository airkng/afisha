package ru.app.persistence.enums;

/** Whether a raw item was recognised as an event. New items start as {@link #UNKNOWN}. */
public enum RawItemStatus {
    EVENT,
    NOT_EVENT,
    UNKNOWN
}
