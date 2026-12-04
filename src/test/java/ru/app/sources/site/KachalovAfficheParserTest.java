package ru.app.sources.site;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import ru.app.sources.site.dto.SiteItem;
import ru.app.sources.site.services.impl.KachalovAfficheParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against a trimmed copy of the real page: five performances, December 2026 and January 2027. */
class KachalovAfficheParserTest {

    private static final String PAGE_URL = "https://teatrkachalov.ru/affiche/base/";
    private static final LocalDate FETCHED_ON = LocalDate.of(2026, 12, 4);

    private final KachalovAfficheParser parser = new KachalovAfficheParser();

    @Test
    void readsEveryPerformanceWithItsDateTitleAndDetails() {
        List<SiteItem> items = parser.parse(fixture(), FETCHED_ON);

        assertThat(items).hasSize(5);
        assertThat(items.get(0)).isEqualTo(new SiteItem(
                "4321/2026-12-01",
                "Ревизор",
                "Ревизор. Н.В.Гоголь, комедия в двух действиях. Основная сцена, 12+",
                "https://teatrkachalov.ru/affiche/detail/?id=4321&date=01.12.2026",
                LocalDate.of(2026, 12, 1)));
        assertThat(items.get(1).text()).isEqualTo("Пять вечеров. Александр Володин, лирическая история в двух действиях. Малая сцена, 12+");
    }

    @Test
    void monthAfterDecemberFallsIntoTheNextYear() {
        List<SiteItem> items = parser.parse(fixture(), FETCHED_ON);

        assertThat(items.get(2).date()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(items.get(3).date()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(items.get(4).date()).isEqualTo(LocalDate.of(2027, 1, 2));
    }

    @Test
    void sameShowOnDifferentDaysGetsDifferentIdsAndATrimmedTitle() {
        List<SiteItem> items = parser.parse(fixture(), FETCHED_ON);

        assertThat(items.get(2).externalId()).isEqualTo("8773/2026-12-31");
        assertThat(items.get(3).externalId()).isEqualTo("8773/2027-01-01");
        assertThat(items.get(3).title()).isEqualTo("Любовь к трем апельсинам");
    }

    @Test
    void firstMonthIsPlacedInTheYearClosestToTheFetchDay() {
        // Fetched in early January while the page still opens with December.
        List<SiteItem> items = parser.parse(fixture(), LocalDate.of(2027, 1, 3));

        assertThat(items.get(0).date()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(items.get(3).date()).isEqualTo(LocalDate.of(2027, 1, 1));
    }

    @Test
    void listingHashIgnoresTheRestOfThePage() {
        String listing = parser.listingHtml(fixture());

        assertThat(listing.startsWith("<div class=\"affiche")).isTrue();
        assertThat(listing.contains("bitrix_sessid")).isFalse();
    }

    @Test
    void pageWithoutTheListingIsAnError() {
        Document page = Jsoup.parse("<html><body><div class=\"news\"></div></body></html>", PAGE_URL);

        assertThatThrownBy(() -> parser.listingHtml(page)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parser.parse(page, FETCHED_ON)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unreadableEntryIsSkippedAndTheRestAreKept() {
        Document page = Jsoup.parse("""
                <div class="affiche"><div class="aff_month" data-month-name="Декабрь">
                  <div class="aff_el"><div class="date"><big>40</big></div>
                    <a href="/affiche/detail/?id=1" class="all"></a><div class="name">Нет такого дня</div></div>
                  <div class="aff_el"><div class="date"><big>5</big></div>
                    <a href="/affiche/detail/?id=2" class="all"></a><div class="name">Женитьба</div></div>
                </div></div>""", PAGE_URL);

        List<SiteItem> items = parser.parse(page, FETCHED_ON);

        assertThat(items).hasSize(1);
        assertThat(items.get(0).title()).isEqualTo("Женитьба");
        assertThat(items.get(0).text()).isEqualTo("Женитьба");
    }

    private Document fixture() {
        try (InputStream in = getClass().getResourceAsStream("/sites/kachalov-affiche.html")) {
            if (in == null) {
                throw new IllegalStateException("sites/kachalov-affiche.html is not on the classpath");
            }
            return Jsoup.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8), PAGE_URL);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
