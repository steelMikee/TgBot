package bot;

import model.Achievement;
import model.UserStats;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BotMessagesTest {

    @Test
    void formatStatistics_whenValidStats_formatsAllFields() {
        UserStats stats = new UserStats(75L, 15L, 3L, 3L);

        String formatted = BotMessages.formatStatistics(stats);

        assertEquals(
                "Статистика:\n" +
                        "• Рабочее время: 75 мин\n" +
                        "• Отдых: 15 мин\n" +
                        "• Рабочих циклов: 3\n" +
                        "• Циклов отдыха: 3",
                formatted
        );
    }


    @Test
    void formatAchievements_whenMixedDates_formatsWithDataAndNullDate() {
        LocalDateTime date = LocalDateTime.of(2026, 5, 10, 14, 30, 5);
        List<Achievement> achievements = List.of(
                new Achievement(date, "Изучил JDBC"),
                new Achievement(null, "Написал тесты")
        );

        String formatted = BotMessages.formatAchievements(achievements);

        assertEquals(
                "Все Ваши Достижения:\n\n" +
                        "10.05.2026 14:30:05\n" +
                        "Изучил JDBC\n\n" +
                        "Дата не указана\n" +
                        "Написал тесты\n\n",
                formatted
        );
    }


    @Test
    void formatAchievements_whenEmptyList_returnsHeaderOnly() {
        String formatted = BotMessages.formatAchievements(Collections.emptyList());

        assertEquals("Все Ваши Достижения:\n\n", formatted);
    }
}
