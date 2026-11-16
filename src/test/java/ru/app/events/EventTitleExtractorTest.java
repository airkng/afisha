package ru.app.events;

import org.junit.jupiter.api.Test;
import ru.app.events.service.EventTitleExtractor;

import static org.assertj.core.api.Assertions.assertThat;

class EventTitleExtractorTest {

    private final EventTitleExtractor extractor = new EventTitleExtractor();

    @Test
    void headlineInCapitalsBecomesTheTitleInOrdinaryCase() {
        assertThat(extractor.extract("ШАХМАТНЫЙ КЛУБ Пятница // 13 ноября // 19.00 Играем блиц-партии"))
                .isEqualTo("Шахматный клуб");
        assertThat(extractor.extract("ЖИВОЙ ДИАЛОГ С ПСИХОЛОГ Четверг // 12 ноября // 18.30 Проведем встречу"))
                .isEqualTo("Живой диалог с психолог");
    }

    @Test
    void headlineStopsAtItsOwnPunctuationAndAtDigits() {
        assertThat(extractor.extract("ПРАВИЛА НА СЕГОДНЯ:* • на входе | от 500₽")).isEqualTo("Правила на сегодня");
        assertThat(extractor.extract("МЫ МЕНЯЕМ ЛОКАЦИЮ. ИСПУГАЛСЯ? ДОЧИТЫВАЙ ДО КОНЦА")).isEqualTo("Мы меняем локацию");
        assertThat(extractor.extract("КОФЕЙНЫЙ ФЕСТИВАЛЬ 16-24 ноября 16 ноября // Весь день")).isEqualTo("Кофейный фестиваль");
    }

    @Test
    void capitalPrepositionOpeningTheNextSentenceIsNotPartOfTheHeadline() {
        assertThat(extractor.extract("КОФЕЙНЫЕ ИГРЫ В последний месяц осени знакомимся с кофейными лотами"))
                .isEqualTo("Кофейные игры");
    }

    @Test
    void withoutHeadlineTheFirstSentenceIsTheTitle() {
        assertThat(extractor.extract("Погода перестала баловать. Мы не в печали. Место: Бар Фомин"))
                .isEqualTo("Погода перестала баловать");
        assertThat(extractor.extract("Каким должен быть современный татарский сувенир?💙 Завтра, 12 ноября, пройдет public talk"))
                .isEqualTo("Каким должен быть современный татарский сувенир?");
    }

    @Test
    void oneCapitalWordIsNotAHeadline() {
        assertThat(extractor.extract("В черном-черном городе стоит черный-черный дом. В этом доме есть комната"))
                .isEqualTo("В черном-черном городе стоит черный-черный дом");
    }

    @Test
    void leadingEmojiAndRubricHashtagAreDropped() {
        assertThat(extractor.extract("❤️ Skuratov running club приглашает на забег по кофейням города! 📅 4 ноября"))
                .isEqualTo("Skuratov running club приглашает на забег по кофейням города!");
        assertThat(extractor.extract("#Лекторий Как перевести на русский язык слова, которых в нём нет? Расскажет переводчик"))
                .isEqualTo("Как перевести на русский язык слова, которых в нём нет?");
    }

    @Test
    void hashtagThatStartsTheSentenceIsKeptWithoutItsSign() {
        assertThat(extractor.extract("#ЛитературнаяРезиденция на ТЕКСТе: переходите по ссылкам!"))
                .isEqualTo("ЛитературнаяРезиденция на ТЕКСТе: переходите по ссылкам!");
    }

    @Test
    void emojiInsideTheTextEndsTheTitle() {
        assertThat(extractor.extract("Приём-приём, гроссмейстеры⚡️ В воскресенье шахматы по расписанию"))
                .isEqualTo("Приём-приём, гроссмейстеры");
    }

    @Test
    void fullStopAfterAnInitialAnAbbreviationOrADigitDoesNotEndTheTitle() {
        assertThat(extractor.extract("Актриса театра имени В. И. Качалова Антонина Иванова проведёт встречу. Вход свободный"))
                .isEqualTo("Актриса театра имени В. И. Качалова Антонина Иванова проведёт встречу");
        assertThat(extractor.extract("Ремонт на ул. Зорге завершился 3.10 и всех ждут. Приходите"))
                .isEqualTo("Ремонт на ул. Зорге завершился 3.10 и всех ждут");
    }

    @Test
    void longTitleIsCutAtAWordWithAnEllipsis() {
        String title = extractor.extract("Дания Жанси станет приглашённым гостем клуба «Лучше обсудим книги» на следующей неделе "
                + "Вместе с участниками встречи и ведущей она обсудит свою новую книгу");

        assertThat(title).isEqualTo("Дания Жанси станет приглашённым гостем клуба «Лучше обсудим книги» на следующей неделе "
                + "Вместе с участниками встречи и…");
    }

    @Test
    void emptyTextGivesEmptyTitle() {
        assertThat(extractor.extract("  ")).isEqualTo("");
    }
}
