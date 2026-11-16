package ru.app.events.service;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Formats one event as a Telegram message: a line with the date, time and
 * venue, then the text of the post the event was taken from and links to
 * every post that mentions it.
 * <p>
 * The event's title is not printed: it is the opening of that same text.
 */
@Component
public class EventMessageFormatter {

    // Telegram rejects messages longer than 4096 characters; the rest is left for the header and links.
    static final int MAX_TEXT_LENGTH = 3500;

    private static final String CALENDAR = "🗓";
    private static final String[] MONTHS = {
            "января", "февраля", "марта", "апреля", "мая", "июня",
            "июля", "августа", "сентября", "октября", "ноября", "декабря"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("H:mm");

    /**
     * @param dateTo     empty for a one-day event
     * @param startTime  may be empty
     * @param venueName  may be empty
     * @param otherLinks links to the other posts about the same event; may be empty
     */
    public String format(LocalDate dateFrom, LocalDate dateTo, LocalTime startTime, String venueName,
                         String text, String link, List<String> otherLinks) {
        StringBuilder message = new StringBuilder(CALENDAR).append(' ').append(dates(dateFrom, dateTo));
        if (startTime != null) {
            message.append(", ").append(TIME.format(startTime));
        }
        if (venueName != null) {
            message.append(" · ").append(venueName);
        }
        message.append("\n\n")
                .append(text.length() > MAX_TEXT_LENGTH ? text.substring(0, MAX_TEXT_LENGTH) + "…" : text)
                .append("\n\n")
                .append(link);
        if (!otherLinks.isEmpty()) {
            message.append("\nЕщё пишут: ").append(String.join(", ", otherLinks));
        }
        return message.toString();
    }

    /** "15 ноября", "5–6 декабря", "30 ноября – 2 декабря". */
    private String dates(LocalDate from, LocalDate to) {
        if (to == null) {
            return day(from);
        }
        if (from.getMonth() == to.getMonth() && from.getYear() == to.getYear()) {
            return from.getDayOfMonth() + "–" + day(to);
        }
        return day(from) + " – " + day(to);
    }

    private String day(LocalDate date) {
        return date.getDayOfMonth() + " " + MONTHS[date.getMonthValue() - 1];
    }
}
