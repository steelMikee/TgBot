package repository;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import model.Achievement;
import model.SessionType;
import model.UserSession;
import model.UserSettings;
import model.UserStats;

public interface UserDataRepository {

    Long recordSession(long chatId, SessionType sessionType, int durationMinutes, LocalDateTime startAt) throws SQLException;

    void completeSession(long sessionId, long chatId, SessionType sessionType, LocalDateTime stopAt) throws SQLException;

    void markSessionStopped(long chatId, LocalDateTime stopAt, long sessionId) throws SQLException;

    UserStats getStatistics(long chatId) throws SQLException;

    void addAchievement(long chatId, String achievementText) throws SQLException;

    List<Achievement> getAchievements(long chatId) throws SQLException;

    List<UserSession> findAllSessions(long chatId) throws SQLException;

    void saveUserSettings(long chatId, UserSettings settings) throws SQLException;

    UserSettings getUserSettings(long chatId) throws SQLException;
}


