package repository;

import config.Config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import model.Achievement;
import model.SessionType;
import model.UserSession;
import model.UserSettings;
import model.UserStats;

public class DataBaseUserDataRepository implements UserDataRepository {

    private static final String INSERT_SESSION_SQL = """
            INSERT INTO user_sessions (chat_id, type, duration, start_at)
            VALUES (?, ?, ?, ?)
            RETURNING id
            """;

    private static final String COMPLETE_SESSION_SQL = """
            UPDATE user_sessions
            SET stop_at = ?, completed = true
            WHERE id = ? AND chat_id = ? AND type = ?
            """;

    private static final String MARK_SESSION_STOPPED_SQL = """
            UPDATE user_sessions
            SET stop_at = ?, completed = false
            WHERE id = ? AND chat_id = ?
            """;

    private static final String SELECT_STATISTICS_SQL = """
            SELECT
                COALESCE(SUM(CASE WHEN type = 'WORK' THEN duration ELSE 0 END), 0) AS work_minutes,
                COALESCE(SUM(CASE WHEN type = 'REST' THEN duration ELSE 0 END), 0) AS rest_minutes,
                COALESCE(SUM(CASE WHEN type = 'WORK' THEN 1 ELSE 0 END), 0) AS work_cycles,
                COALESCE(SUM(CASE WHEN type = 'REST' THEN 1 ELSE 0 END), 0) AS rest_cycles
            FROM user_sessions
            WHERE chat_id = ? AND completed = true
            """;

    private static final String INSERT_ACHIEVEMENT_SQL = """
            INSERT INTO user_achievements (chat_id, text_achievements, date_time)
            VALUES (?, ?, ?)
            """;

    private static final String SELECT_ACHIEVEMENTS_SQL = """
            SELECT text_achievements, date_time
            FROM user_achievements
            WHERE chat_id = ?
            ORDER BY date_time ASC
            """;

    private static final String SELECT_ALL_SESSIONS_SQL = """
            SELECT id, chat_id, type, duration, start_at, stop_at, completed
            FROM user_sessions
            WHERE chat_id = ?
            ORDER BY start_at ASC
            """;

    private static final String UPSERT_USER_SETTINGS_SQL = """
            INSERT INTO user_settings (chat_id, work_duration, rest_duration)
            VALUES (?, ?, ?)
            ON CONFLICT (chat_id) DO UPDATE
            SET work_duration = EXCLUDED.work_duration,
                rest_duration = EXCLUDED.rest_duration
            """;

    private static final String SELECT_USER_SETTINGS_SQL =
            "SELECT work_duration, rest_duration FROM user_settings WHERE chat_id = ?";



    private final ConnectionProvider connectionProvider;


    public DataBaseUserDataRepository(Config config) {
        this(new ConnectionProvider(config));
    }


    public DataBaseUserDataRepository(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }



    @Override
    public Long recordSession(long chatId, SessionType sessionType, int durationMinutes,
                              LocalDateTime startAt) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_SESSION_SQL)) {
            statement.setLong(1, chatId);
            statement.setString(2, sessionType.name());
            statement.setInt(3, durationMinutes);
            statement.setObject(4, startAt);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getLong("id");
                }
            }
            throw new SQLException("Не удалось получить сгенерированный ID сессии.");
        }
    }



    @Override
    public void completeSession(long sessionId, long chatId, SessionType sessionType,
                                LocalDateTime stopAt) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(COMPLETE_SESSION_SQL)) {
            statement.setObject(1, stopAt);
            statement.setLong(2, sessionId);
            statement.setLong(3, chatId);
            statement.setString(4, sessionType.name());

            int rowsAffected = statement.executeUpdate();
            if (rowsAffected == 0) {
                throw new SQLException(String.format(
                        "Не удалось закрыть сессию. Запись не найдена для id=%d, chat_id=%d, type='%s'",
                        sessionId, chatId, sessionType.name()
                ));
            }
        }
    }



    @Override
    public void markSessionStopped(long chatId, LocalDateTime stopAt, long sessionId) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(MARK_SESSION_STOPPED_SQL)) {
            statement.setObject(1, stopAt);
            statement.setLong(2, sessionId);
            statement.setLong(3, chatId);
            statement.executeUpdate();
        }
    }



    @Override
    public UserStats getStatistics(long chatId) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_STATISTICS_SQL)) {
            statement.setLong(1, chatId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return new UserStats(
                            resultSet.getLong("work_minutes"),
                            resultSet.getLong("rest_minutes"),
                            resultSet.getLong("work_cycles"),
                            resultSet.getLong("rest_cycles")
                    );
                }
                return new UserStats(0, 0, 0, 0);
            }
        }
    }



    @Override
    public void addAchievement(long chatId, String achievementText) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_ACHIEVEMENT_SQL)) {
            statement.setLong(1, chatId);
            statement.setString(2, achievementText);
            statement.setObject(3, LocalDateTime.now());
            statement.executeUpdate();
        }
    }



    @Override
    public List<Achievement> getAchievements(long chatId) throws SQLException {
        List<Achievement> achievements = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ACHIEVEMENTS_SQL)) {
            statement.setLong(1, chatId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Timestamp timestamp = resultSet.getTimestamp("date_time");
                    LocalDateTime dateTime = (timestamp != null) ? timestamp.toLocalDateTime() : null;
                    achievements.add(new Achievement(dateTime, resultSet.getString("text_achievements")));
                }
            }
        }
        return achievements;
    }



    @Override
    public List<UserSession> findAllSessions(long chatId) throws SQLException {
        List<UserSession> sessions = new ArrayList<>();
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL_SESSIONS_SQL)) {
            statement.setLong(1, chatId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Timestamp startTs = resultSet.getTimestamp("start_at");
                    LocalDateTime startAt = (startTs != null) ? startTs.toLocalDateTime() : null;

                    Timestamp stopTs = resultSet.getTimestamp("stop_at");
                    LocalDateTime stopAt = (stopTs != null) ? stopTs.toLocalDateTime() : null;

                    sessions.add(new UserSession(
                            resultSet.getLong("id"),
                            resultSet.getLong("chat_id"),
                            SessionType.fromString(resultSet.getString("type")),
                            resultSet.getInt("duration"),
                            startAt,
                            stopAt,
                            resultSet.getBoolean("completed")
                    ));
                }
            }
        }
        return sessions;
    }



    @Override
    public void saveUserSettings(long chatId, UserSettings settings) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPSERT_USER_SETTINGS_SQL)) {
            statement.setLong(1, chatId);
            statement.setInt(2, settings.workDuration());
            statement.setInt(3, settings.restDuration());
            statement.executeUpdate();
        }
    }



    @Override
    public UserSettings getUserSettings(long chatId) throws SQLException {
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_USER_SETTINGS_SQL)) {
            statement.setLong(1, chatId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return new UserSettings(
                            resultSet.getInt("work_duration"),
                            resultSet.getInt("rest_duration")
                    );
                }
            }
        }
        return null;
    }
}

