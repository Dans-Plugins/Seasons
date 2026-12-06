package com.dansplugins.seasons;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeasonCalendarTest {

    /** Spring 3, summer 4, autumn 5, winter 6: distinct lengths so off-by-one errors show. */
    private static SeasonCalendar uneven() {
        Map<Season, Integer> days = new EnumMap<>(Season.class);
        days.put(Season.SPRING, 3);
        days.put(Season.SUMMER, 4);
        days.put(Season.AUTUMN, 5);
        days.put(Season.WINTER, 6);
        return new SeasonCalendar(days);
    }

    @Test
    void yearLengthIsSumOfSeasons() {
        assertEquals(18, uneven().yearLength());
    }

    @Test
    void firstDayOfEachSeasonFollowsTheOneBefore() {
        SeasonCalendar calendar = uneven();
        assertEquals(1, calendar.firstDayOf(Season.SPRING));
        assertEquals(4, calendar.firstDayOf(Season.SUMMER));
        assertEquals(8, calendar.firstDayOf(Season.AUTUMN));
        assertEquals(13, calendar.firstDayOf(Season.WINTER));
    }

    @Test
    void dateOfMapsSeasonBoundaries() {
        SeasonCalendar calendar = uneven();
        assertEquals(new CalendarDate(Season.SPRING, 1), calendar.dateOf(1));
        assertEquals(new CalendarDate(Season.SPRING, 3), calendar.dateOf(3));
        assertEquals(new CalendarDate(Season.SUMMER, 1), calendar.dateOf(4));
        assertEquals(new CalendarDate(Season.AUTUMN, 5), calendar.dateOf(12));
        assertEquals(new CalendarDate(Season.WINTER, 1), calendar.dateOf(13));
        assertEquals(new CalendarDate(Season.WINTER, 6), calendar.dateOf(18));
    }

    @Test
    void dateOfRejectsDaysOutsideTheYear() {
        SeasonCalendar calendar = uneven();
        assertThrows(IllegalArgumentException.class, () -> calendar.dateOf(0));
        assertThrows(IllegalArgumentException.class, () -> calendar.dateOf(19));
    }

    @Test
    void dayOfYearInvertsDateOf() {
        SeasonCalendar calendar = uneven();
        for (int day = 1; day <= calendar.yearLength(); day++) {
            assertEquals(day, calendar.dayOfYear(calendar.dateOf(day)));
        }
    }

    @Test
    void dayOfYearRejectsDayBeyondSeasonLength() {
        assertThrows(IllegalArgumentException.class,
                () -> uneven().dayOfYear(new CalendarDate(Season.SPRING, 4)));
    }

    @Test
    void nextDayStaysInSeasonUntilItsLastDay() {
        assertEquals(new CalendarDate(Season.SUMMER, 3), uneven().nextDay(new CalendarDate(Season.SUMMER, 2)));
    }

    @Test
    void nextDayRollsIntoNextSeasonAfterLastDay() {
        assertEquals(new CalendarDate(Season.AUTUMN, 1), uneven().nextDay(new CalendarDate(Season.SUMMER, 4)));
    }

    @Test
    void nextDayRollsFromLastDayOfWinterToStartOfYear() {
        assertEquals(CalendarDate.startOfYear(), uneven().nextDay(new CalendarDate(Season.WINTER, 6)));
    }

    @Test
    void nextDayWalksTheWholeYearInOrder() {
        SeasonCalendar calendar = uneven();
        CalendarDate date = CalendarDate.startOfYear();
        for (int day = 2; day <= calendar.yearLength(); day++) {
            date = calendar.nextDay(date);
            assertEquals(calendar.dateOf(day), date);
        }
    }

    @Test
    void nextDayRejectsDayBeyondSeasonLength() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> uneven().nextDay(new CalendarDate(Season.SUMMER, 5)));
        assertTrue(e.getMessage().contains("summer day 5"), e.getMessage());
    }

    @Test
    void oneDaySeasonsGiveEachSeasonOneDayOfTheYear() {
        Map<Season, Integer> days = new EnumMap<>(Season.class);
        for (Season season : Season.values()) {
            days.put(season, 1);
        }
        SeasonCalendar calendar = new SeasonCalendar(days);
        assertEquals(4, calendar.yearLength());
        assertEquals(new CalendarDate(Season.SUMMER, 1), calendar.dateOf(2));
        assertEquals(4, calendar.dayOfYear(new CalendarDate(Season.WINTER, 1)));
        assertEquals(new CalendarDate(Season.AUTUMN, 1), calendar.nextDay(new CalendarDate(Season.SUMMER, 1)));
        assertEquals(CalendarDate.startOfYear(), calendar.nextDay(new CalendarDate(Season.WINTER, 1)));
    }

    @Test
    void defaultYearPutsAutumnDaySevenOnDaySixtyThree() {
        // The example reply in COMMANDS.md: "It is autumn, day 7 of 28 (day 63 of 112 in the year)."
        SeasonCalendar calendar = SeasonCalendar.fromConfig(new YamlConfiguration());
        assertEquals(112, calendar.yearLength());
        assertEquals(63, calendar.dayOfYear(new CalendarDate(Season.AUTUMN, 7)));
    }

    @Test
    void constructorKeepsItsOwnCopyOfTheLengths() {
        Map<Season, Integer> days = new EnumMap<>(Season.class);
        for (Season season : Season.values()) {
            days.put(season, 7);
        }
        SeasonCalendar calendar = new SeasonCalendar(days);
        days.put(Season.SPRING, 50);
        days.remove(Season.WINTER);
        assertEquals(7, calendar.daysIn(Season.SPRING));
        assertEquals(7, calendar.daysIn(Season.WINTER));
        assertEquals(28, calendar.yearLength());
    }

    @Test
    void constructorRejectsNegativeLengthAndNamesTheSeason() {
        Map<Season, Integer> days = new EnumMap<>(Season.class);
        for (Season season : Season.values()) {
            days.put(season, 7);
        }
        days.put(Season.AUTUMN, -3);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new SeasonCalendar(days));
        assertTrue(e.getMessage().contains("autumn"), e.getMessage());
    }

    @Test
    void clampKeepsSeasonAndShortensDayToSeasonLength() {
        assertEquals(new CalendarDate(Season.SPRING, 3), uneven().clamp(new CalendarDate(Season.SPRING, 20)));
    }

    @Test
    void clampLeavesDateThatFitsUnchanged() {
        CalendarDate date = new CalendarDate(Season.WINTER, 6);
        assertSame(date, uneven().clamp(date));
    }

    @Test
    void constructorRejectsMissingOrNonPositiveLengths() {
        Map<Season, Integer> days = new EnumMap<>(Season.class);
        days.put(Season.SPRING, 1);
        days.put(Season.SUMMER, 1);
        days.put(Season.AUTUMN, 1);
        assertThrows(IllegalArgumentException.class, () -> new SeasonCalendar(days));
        days.put(Season.WINTER, 0);
        assertThrows(IllegalArgumentException.class, () -> new SeasonCalendar(days));
    }

    @Test
    void fromConfigReadsEachSeasonLength() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("calendar.days-per-season.spring", 3);
        config.set("calendar.days-per-season.summer", 4);
        config.set("calendar.days-per-season.autumn", 5);
        config.set("calendar.days-per-season.winter", 6);
        SeasonCalendar calendar = SeasonCalendar.fromConfig(config);
        assertEquals(3, calendar.daysIn(Season.SPRING));
        assertEquals(4, calendar.daysIn(Season.SUMMER));
        assertEquals(5, calendar.daysIn(Season.AUTUMN));
        assertEquals(6, calendar.daysIn(Season.WINTER));
    }

    @Test
    void fromConfigDefaultsMissingSeasons() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("calendar.days-per-season.winter", 10);
        SeasonCalendar calendar = SeasonCalendar.fromConfig(config);
        assertEquals(SeasonCalendar.DEFAULT_DAYS_PER_SEASON, calendar.daysIn(Season.SPRING));
        assertEquals(10, calendar.daysIn(Season.WINTER));
    }

    @Test
    void fromConfigRejectsNonPositiveOrNonNumericLengths() {
        YamlConfiguration zero = new YamlConfiguration();
        zero.set("calendar.days-per-season.summer", 0);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SeasonCalendar.fromConfig(zero));
        assertTrue(e.getMessage().contains("calendar.days-per-season.summer"), e.getMessage());

        YamlConfiguration text = new YamlConfiguration();
        text.set("calendar.days-per-season.autumn", "long");
        assertThrows(IllegalArgumentException.class, () -> SeasonCalendar.fromConfig(text));
    }

    @Test
    void fromConfigRejectsFractionalLengthRatherThanRoundingIt() {
        YamlConfiguration fraction = new YamlConfiguration();
        fraction.set("calendar.days-per-season.spring", 2.5);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SeasonCalendar.fromConfig(fraction));
        assertTrue(e.getMessage().contains("calendar.days-per-season.spring"), e.getMessage());
        assertTrue(e.getMessage().contains("'2.5'"), e.getMessage());
    }

    @Test
    void fromConfigRejectsNegativeLengthAndQuotesTheValue() {
        YamlConfiguration negative = new YamlConfiguration();
        negative.set("calendar.days-per-season.winter", -4);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SeasonCalendar.fromConfig(negative));
        assertTrue(e.getMessage().contains("calendar.days-per-season.winter"), e.getMessage());
        assertTrue(e.getMessage().contains("'-4'"), e.getMessage());
    }

    @Test
    void fromConfigAcceptsALengthOfOneDay() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("calendar.days-per-season.summer", 1);
        assertEquals(1, SeasonCalendar.fromConfig(config).daysIn(Season.SUMMER));
    }

    @Test
    void bundledConfigMatchesDefaults() throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            assertNotNull(in, "config.yml must be on the classpath");
            YamlConfiguration config = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            SeasonCalendar calendar = SeasonCalendar.fromConfig(config);
            for (Season season : Season.values()) {
                assertTrue(config.contains("calendar.days-per-season." + season.key()), season.key());
                assertEquals(SeasonCalendar.DEFAULT_DAYS_PER_SEASON, calendar.daysIn(season));
            }
        }
    }
}
