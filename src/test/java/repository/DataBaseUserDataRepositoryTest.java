package repository;

import model.Achievement;
import model.SessionType;
import model.UserSession;
import model.UserSettings;
import model.UserStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataBaseUserDataRepositoryTest {

    @Mock
    private Connection connection;
    @Mock
    private PreparedStatement preparedStatement;
    @Mock
    private ResultSet resultSet;
    @Mock
    private ConnectionProvider connectionProvider;

    private DataBaseUserDataRepository repository;


    @BeforeEach
    void setUp() throws SQLException {
        when(connectionProvider.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(preparedStatement);

        repository = new DataBaseUserDataRepository(connectionProvider);
    }


    @Test
    void recordSession_whenIdReturned_returnsGeneratedId() throws SQLException {
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getLong("id")).thenReturn(10L);

        Long id = repository.recordSession(1L, SessionType.WORK, 25, LocalDateTime.now());
        assertNotNull(id);
        assertEquals(10L, id);
    }


    @Test
    void recordSession_whenNoIdReturned_throwsSqlException() throws SQLException {
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(false);

        assertThrows(SQLException.class,
                () -> repository.recordSession(1L, SessionType.WORK, 25, LocalDateTime.now()));
    }


    @Test
    void completeSession_whenRowUpdated_completesWithoutError() throws SQLException {
        LocalDateTime stopAt = LocalDateTime.now();
        when(preparedStatement.executeUpdate()).thenReturn(1);

        assertDoesNotThrow(() -> repository.completeSession(10L, 1L, SessionType.WORK, stopAt));
        verify(preparedStatement).setObject(1, stopAt);
        verify(preparedStatement).setLong(2, 10L);
        verify(preparedStatement).setLong(3, 1L);
        verify(preparedStatement).setString(4, "WORK");
    }


    @Test
    void completeSession_whenNoRowsUpdated_throwsSqlException() throws SQLException {
        LocalDateTime stopAt = LocalDateTime.now();
        when(preparedStatement.executeUpdate()).thenReturn(0);

        assertThrows(SQLException.class,
                () -> repository.completeSession(10L, 1L, SessionType.REST, stopAt));
    }


    @Test
    void completeSession_whenDatabaseFails_throwsSqlException() throws SQLException {
        LocalDateTime stopAt = LocalDateTime.now();
        when(preparedStatement.executeUpdate()).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class,
                () -> repository.completeSession(10L, 1L, SessionType.WORK, stopAt));
    }


    @Test
    void markSessionStopped_whenRowUpdated_completesWithoutError() throws SQLException {
        LocalDateTime stopAt = LocalDateTime.now();
        when(preparedStatement.executeUpdate()).thenReturn(1);

        assertDoesNotThrow(() -> repository.markSessionStopped(1L, stopAt, 10L));
        verify(preparedStatement).setObject(1, stopAt);
        verify(preparedStatement).setLong(2, 10L);
        verify(preparedStatement).setLong(3, 1L);
    }


    @Test
    void markSessionStopped_whenDatabaseFails_throwsSqlException() throws SQLException {
        LocalDateTime stopAt = LocalDateTime.now();
        when(preparedStatement.executeUpdate()).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class,
                () -> repository.markSessionStopped(1L, stopAt, 10L));
    }


    @Test
    void getStatistics_whenRowExists_returnsStats() throws SQLException {
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getLong("work_minutes")).thenReturn(100L);
        when(resultSet.getLong("rest_minutes")).thenReturn(50L);
        when(resultSet.getLong("work_cycles")).thenReturn(3L);
        when(resultSet.getLong("rest_cycles")).thenReturn(3L);

        UserStats stats = repository.getStatistics(1L);
        assertNotNull(stats);
        assertEquals(100L, stats.workMinutes());
        assertEquals(50L, stats.restMinutes());
        assertEquals(3L, stats.workCycles());
        assertEquals(3L, stats.restCycles());
    }


    @Test
    void getStatistics_whenResultSetEmpty_returnsZeroStats() throws SQLException {
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(false);

        UserStats stats = repository.getStatistics(1L);
        assertEquals(0L, stats.workMinutes());
        assertEquals(0L, stats.restMinutes());
        assertEquals(0L, stats.workCycles());
        assertEquals(0L, stats.restCycles());
    }


    @Test
    void getStatistics_whenDatabaseFails_throwsSqlException() throws SQLException {
        when(preparedStatement.executeQuery()).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> repository.getStatistics(1L));
    }


    @Test
    void getAchievements_whenRowsExist_returnsAchievements() throws SQLException {
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getString("text_achievements")).thenReturn("Master");
        when(resultSet.getTimestamp("date_time")).thenReturn(Timestamp.valueOf(LocalDateTime.now()));

        List<Achievement> list = repository.getAchievements(1L);
        assertNotNull(list);
        assertEquals(1, list.size());
        assertEquals("Master", list.get(0).text());
    }


    @Test
    void addAchievement_whenRowInserted_completesWithoutError() throws SQLException {
        when(preparedStatement.executeUpdate()).thenReturn(1);

        assertDoesNotThrow(() -> repository.addAchievement(1L, "Done!"));
        verify(preparedStatement).setLong(1, 1L);
        verify(preparedStatement).setString(2, "Done!");
    }


    @Test
    void addAchievement_whenDatabaseFails_throwsSqlException() throws SQLException {
        when(preparedStatement.executeUpdate()).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> repository.addAchievement(1L, "Done!"));
    }


    @Test
    void getUserSettings_whenRowExists_returnsSettings() throws SQLException {
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getInt("work_duration")).thenReturn(25);
        when(resultSet.getInt("rest_duration")).thenReturn(5);

        UserSettings settings = repository.getUserSettings(1L);
        assertNotNull(settings);
        assertEquals(25, settings.workDuration());
        assertEquals(5, settings.restDuration());
    }


    @Test
    void getUserSettings_whenNotFound_returnsNull() throws SQLException {
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(false);

        assertNull(repository.getUserSettings(1L));
    }


    @Test
    void getUserSettings_whenDatabaseFails_throwsSqlException() throws SQLException {
        when(preparedStatement.executeQuery()).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> repository.getUserSettings(1L));
    }


    @Test
    void saveUserSettings_whenRowUpdated_completesWithoutError() throws SQLException {
        when(preparedStatement.executeUpdate()).thenReturn(1);

        assertDoesNotThrow(() -> repository.saveUserSettings(1L, new UserSettings(30, 10)));
        verify(preparedStatement).setLong(1, 1L);
        verify(preparedStatement).setInt(2, 30);
        verify(preparedStatement).setInt(3, 10);
    }


    @Test
    void saveUserSettings_whenDatabaseFails_throwsSqlException() throws SQLException {
        when(preparedStatement.executeUpdate()).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> repository.saveUserSettings(1L, new UserSettings(30, 10)));
    }


    @Test
    void findAllSessions_whenRowsExist_returnsSessionList() throws SQLException {
        LocalDateTime start = LocalDateTime.of(2026, 5, 1, 10, 0);
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getLong("id")).thenReturn(1L);
        when(resultSet.getLong("chat_id")).thenReturn(1L);
        when(resultSet.getString("type")).thenReturn("WORK");
        when(resultSet.getInt("duration")).thenReturn(25);
        when(resultSet.getTimestamp("start_at")).thenReturn(Timestamp.valueOf(start));
        when(resultSet.getTimestamp("stop_at")).thenReturn(null);
        when(resultSet.getBoolean("completed")).thenReturn(false);

        List<UserSession> sessions = repository.findAllSessions(1L);
        assertEquals(1, sessions.size());
        assertEquals(SessionType.WORK, sessions.get(0).type());
        assertNull(sessions.get(0).stopAt());
    }


    @Test
    void findAllSessions_whenDatabaseFails_throwsSqlException() throws SQLException {
        when(preparedStatement.executeQuery()).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> repository.findAllSessions(1L));
    }
}
