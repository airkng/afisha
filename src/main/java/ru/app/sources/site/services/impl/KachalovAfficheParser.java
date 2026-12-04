package ru.app.sources.site.services.impl;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;
import ru.app.sources.site.dto.SiteItem;
import ru.app.sources.site.services.SiteEventParser;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the playbill of the Kachalov theatre, {@code teatrkachalov.ru/affiche/base/}.
 * <p>
 * The page is one {@code div.affiche} with a {@code div.aff_month} per
 * month ({@code data-month-name="Декабрь"}) holding a {@code div.aff_el}
 * per performance: the day in {@code .date big}, then {@code .author}
 * lines (the first is the stage), {@code .name}, {@code .genre} and
 * {@code .age_rating}, and a link to the show's page.
 * <p>
 * The page prints no year and no start time. The year is worked out from
 * the day the page was fetched: the first month is placed in the year
 * that puts it closest to that day, and every month after one that is
 * later in the calendar moves to the next year (December, January,
 * February → 2026, 2027, 2027). Start times stay unknown.
 */
@Component
@Slf4j
public class KachalovAfficheParser implements SiteEventParser {

    public static final String SOURCE_CODE = "kachalov";

    private static final String SITE = "https://teatrkachalov.ru";
    private static final Pattern SHOW_ID = Pattern.compile("[?&]id=(\\d+)");
    private static final DateTimeFormatter LINK_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String STAGE_SUFFIX = "сцена";
    private static final int HALF_A_YEAR = 6;

    private static final Map<String, Integer> MONTHS = Map.ofEntries(
            Map.entry("январь", 1), Map.entry("февраль", 2), Map.entry("март", 3),
            Map.entry("апрель", 4), Map.entry("май", 5), Map.entry("июнь", 6),
            Map.entry("июль", 7), Map.entry("август", 8), Map.entry("сентябрь", 9),
            Map.entry("октябрь", 10), Map.entry("ноябрь", 11), Map.entry("декабрь", 12));

    @Override
    public String sourceCode() {
        return SOURCE_CODE;
    }

    @Override
    public String listingHtml(Document page) {
        return listing(page).outerHtml();
    }

    @Override
    public List<SiteItem> parse(Document page, LocalDate today) {
        List<SiteItem> items = new ArrayList<>();
        Integer previousMonth = null;
        int year = 0;

        for (Element monthBlock : listing(page).select("div.aff_month")) {
            String monthName = monthBlock.attr("data-month-name").trim().toLowerCase(Locale.ROOT);
            Integer month = MONTHS.get(monthName);
            if (month == null) {
                log.warn("Kachalov: skipping a month block with an unknown name '{}'", monthName);
                continue;
            }

            year = previousMonth == null ? yearClosestTo(today, month) : (month < previousMonth ? year + 1 : year);
            previousMonth = month;

            for (Element entry : monthBlock.select("div.aff_el")) {
                try {
                    items.add(toItem(entry, year, month));
                } catch (RuntimeException e) {
                    log.warn("Kachalov: skipping an unreadable entry in {} {}: {}", monthName, year, e.getMessage());
                }
            }
        }

        log.info("Kachalov: parsed {} performances", items.size());
        return items;
    }

    private Element listing(Document page) {
        Element listing = page.selectFirst("div.affiche");
        if (listing == null) {
            throw new IllegalStateException("Kachalov: no div.affiche on the page — the site's markup has changed");
        }
        return listing;
    }

    private int yearClosestTo(LocalDate today, int month) {
        int difference = month - today.getMonthValue();
        if (difference > HALF_A_YEAR) {
            return today.getYear() - 1;
        }
        if (difference < -HALF_A_YEAR) {
            return today.getYear() + 1;
        }
        return today.getYear();
    }

    private SiteItem toItem(Element entry, int year, int month) {
        LocalDate date = date(entry, year, month);

        Element link = entry.selectFirst("a[href*=affiche/detail]");
        if (link == null) {
            throw new IllegalStateException("no link to the show's page");
        }
        Matcher id = SHOW_ID.matcher(link.attr("href"));
        if (!id.find()) {
            throw new IllegalStateException("no show id in " + link.attr("href"));
        }
        String showId = id.group(1);

        String title = textOf(entry, ".name");
        if (title.isEmpty()) {
            throw new IllegalStateException("no show name");
        }

        String url = SITE + "/affiche/detail/?id=" + showId + "&date=" + LINK_DATE.format(date);
        return new SiteItem(showId + "/" + date, title, description(entry, title), url, date);
    }

    private LocalDate date(Element entry, int year, int month) {
        String day = textOf(entry, ".date big");
        try {
            return LocalDate.of(year, month, Integer.parseInt(day));
        } catch (NumberFormatException | DateTimeException e) {
            throw new IllegalStateException("bad day '" + day + "'", e);
        }
    }

    /** "Ревизор. Н.В.Гоголь, комедия в двух действиях. Основная сцена, 12+" */
    private String description(Element entry, String title) {
        String stage = null;
        List<String> about = new ArrayList<>();
        for (Element author : entry.select(".author")) {
            String line = author.text().trim();
            if (line.isEmpty()) {
                continue;
            }
            if (stage == null && line.toLowerCase(Locale.ROOT).endsWith(STAGE_SUFFIX)) {
                stage = line;
            } else {
                about.add(line);
            }
        }
        for (Element genre : entry.select(".genre")) {
            if (!genre.text().isBlank()) {
                about.add(genre.text().trim());
            }
        }

        List<String> place = new ArrayList<>();
        if (stage != null) {
            place.add(stage);
        }
        String age = textOf(entry, ".age_rating");
        if (!age.isEmpty()) {
            place.add(age);
        }

        StringBuilder text = new StringBuilder(title);
        if (!about.isEmpty()) {
            text.append(". ").append(String.join(", ", about));
        }
        if (!place.isEmpty()) {
            text.append(". ").append(String.join(", ", place));
        }
        return text.toString();
    }

    private String textOf(Element entry, String selector) {
        Element element = entry.selectFirst(selector);
        return element == null ? "" : element.text().trim();
    }
}
