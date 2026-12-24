package model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ModelTest {

    @Test
    void sessionType_whenValueOfCalled_returnsExpectedEnum() {
        assertEquals(SessionType.WORK, SessionType.valueOf("WORK"));
        assertEquals(SessionType.REST, SessionType.valueOf("REST"));
    }


    @Test
    void userSettings_whenCreated_returnsFields() {
        UserSettings settings = new UserSettings(25, 5);
        assertEquals(25, settings.workDuration());
        assertEquals(5, settings.restDuration());
    }


    @Test
    void userStats_whenCreated_returnsFields() {
        UserStats stats = new UserStats(100L, 50L, 5L, 5L);
        assertEquals(100L, stats.workMinutes());
        assertEquals(50L, stats.restMinutes());
        assertEquals(5L, stats.workCycles());
        assertEquals(5L, stats.restCycles());
    }


    @Test
    void achievement_whenCreated_returnsFields() {
        LocalDateTime now = LocalDateTime.now();
        Achievement achievement = new Achievement(now, "First Pomodoro");
        assertEquals(now, achievement.dateTime());
        assertEquals("First Pomodoro", achievement.text());
    }


    @Test
    void userSession_whenCreated_returnsFields() {
        LocalDateTime now = LocalDateTime.now();
        UserSession session = new UserSession(1L, 123L, SessionType.WORK, 25, now, now.plusMinutes(25), true);
        assertEquals(1L, session.id());
        assertEquals(123L, session.chatId());
        assertEquals(SessionType.WORK, session.type());
        assertEquals(25, session.duration());
        assertEquals(now, session.startAt());
        assertEquals(now.plusMinutes(25), session.stopAt());
        assertTrue(session.completed());
    }
}

