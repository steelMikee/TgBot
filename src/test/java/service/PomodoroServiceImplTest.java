package service;

import bot.BotMessages;
import model.Achievement;
import model.SessionType;
import model.UserSession;
import model.UserSettings;
import model.UserStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import repository.UserDataRepository;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PomodoroServiceImplTest {

    @Mock
    private UserDataRepository userDataRepository;
    @Mock
    private TelegramClient telegramClient;
    @Mock
    private CsvExporter csvExporter;
    @Mock
    private ScheduledExecutorService scheduler;
    @Mock
    private ScheduledFuture<?> scheduledFuture;
    @Captor
    private ArgumentCaptor<SendMessage> messageCaptor;

    private PomodoroServiceImpl service;


    @BeforeEach
    void setUp() {
        service = new PomodoroServiceImpl(userDataRepository, telegramClient, csvExporter, scheduler);
    }


    @Test
    void startPomodoro_whenNoActiveTimer_startsTimerAndSendsNotification() throws SQLException, TelegramApiException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenReturn(1L);
        doReturn(scheduledFuture).when(scheduler)
                .schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));

        service.startPomodoro(100L, 25, 5);

        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals("100", messageCaptor.getValue().getChatId());
        assertEquals(BotMessages.workPeriodStarted(25), messageCaptor.getValue().getText());
        verify(scheduler).schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));
    }


    @Test
    void startPomodoro_whenTimerAlreadyRunning_preventsDuplicateStart() throws SQLException, TelegramApiException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenReturn(1L);
        doReturn(scheduledFuture).when(scheduler)
                .schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));

        service.startPomodoro(100L, 25, 5);
        service.startPomodoro(100L, 25, 5);

        verify(userDataRepository, times(1)).recordSession(anyLong(), any(), anyInt(), any());
        verify(telegramClient, times(2)).execute(messageCaptor.capture());
        assertEquals(BotMessages.TIMER_ALREADY_RUNNING, messageCaptor.getAllValues().get(1).getText());
    }


    @Test
    void startPomodoro_whenWorkAndRestComplete_executesTasksAndCleansUpState() throws SQLException, TelegramApiException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenReturn(1L);
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.REST), eq(5), any(LocalDateTime.class)))
                .thenReturn(2L);
        doReturn(scheduledFuture).when(scheduler)
                .schedule(any(Runnable.class), anyLong(), eq(TimeUnit.MINUTES));

        service.startPomodoro(100L, 25, 5);

        ArgumentCaptor<Runnable> workTaskCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).schedule(workTaskCaptor.capture(), eq(25L), eq(TimeUnit.MINUTES));
        workTaskCaptor.getValue().run();

        verify(userDataRepository).completeSession(eq(1L), eq(100L), eq(SessionType.WORK), any(LocalDateTime.class));
        verify(userDataRepository).recordSession(eq(100L), eq(SessionType.REST), eq(5), any(LocalDateTime.class));

        ArgumentCaptor<Runnable> restTaskCaptor = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).schedule(restTaskCaptor.capture(), eq(5L), eq(TimeUnit.MINUTES));
        restTaskCaptor.getValue().run();

        verify(userDataRepository).completeSession(eq(2L), eq(100L), eq(SessionType.REST), any(LocalDateTime.class));

        service.stopPomodoro(100L);
        verify(userDataRepository, never()).markSessionStopped(anyLong(), any(), anyLong());

        verify(telegramClient, atLeast(5)).execute(messageCaptor.capture());
        List<String> texts = messageCaptor.getAllValues().stream().map(SendMessage::getText).toList();
        assertTrue(texts.contains(BotMessages.workPeriodStarted(25)));
        assertTrue(texts.contains(BotMessages.timeToRest()));
        assertTrue(texts.contains(BotMessages.restPeriodStarted(5)));
        assertTrue(texts.contains(BotMessages.restPeriodEnded()));
        assertEquals(BotMessages.NO_ACTIVE_TIMER, texts.get(texts.size() - 1));
    }


    @Test
    void startPomodoro_whenRepositoryThrowsSqlException_throwsAndDoesNotSchedule() throws SQLException, TelegramApiException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> service.startPomodoro(100L, 25, 5));

        verifyNoInteractions(scheduler);
        verifyNoInteractions(telegramClient);

        service.stopPomodoro(100L);
        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.NO_ACTIVE_TIMER, messageCaptor.getValue().getText());
    }


    @Test
    void startPomodoro_whenTelegramThrowsException_handlesGracefully() throws SQLException, TelegramApiException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenReturn(1L);
        doReturn(scheduledFuture).when(scheduler)
                .schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));
        doThrow(new TelegramApiException("Telegram error")).when(telegramClient).execute(any(SendMessage.class));

        assertDoesNotThrow(() -> service.startPomodoro(100L, 25, 5));
        verify(scheduler).schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));
    }


    @Test
    void stopPomodoro_whenActiveTimer_cancelsTaskAndMarksStopped() throws SQLException, TelegramApiException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenReturn(10L);
        doReturn(scheduledFuture).when(scheduler)
                .schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));

        service.startPomodoro(100L, 25, 5);
        service.stopPomodoro(100L);

        verify(scheduledFuture).cancel(false);
        verify(userDataRepository).markSessionStopped(eq(100L), any(LocalDateTime.class), eq(10L));

        verify(telegramClient, times(2)).execute(messageCaptor.capture());
        assertEquals(BotMessages.TIMER_STOPPED, messageCaptor.getAllValues().get(1).getText());
    }


    @Test
    void stopPomodoro_whenNoActiveTimer_sendsNoActiveTimerMessage() throws SQLException, TelegramApiException {
        service.stopPomodoro(999L);

        verify(userDataRepository, never()).markSessionStopped(anyLong(), any(), anyLong());
        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.NO_ACTIVE_TIMER, messageCaptor.getValue().getText());
    }


    @Test
    void stopPomodoro_whenTelegramThrowsException_stillCancelsTaskAndClosesSession() throws SQLException, TelegramApiException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenReturn(10L);
        doReturn(scheduledFuture).when(scheduler)
                .schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));

        service.startPomodoro(100L, 25, 5);
        doThrow(new TelegramApiException("Telegram error")).when(telegramClient).execute(any(SendMessage.class));

        assertDoesNotThrow(() -> service.stopPomodoro(100L));
        verify(scheduledFuture).cancel(false);
        verify(userDataRepository).markSessionStopped(eq(100L), any(LocalDateTime.class), eq(10L));
    }


    @Test
    void stopPomodoro_whenRepositoryThrowsSqlException_throwsSqlException() throws SQLException {
        when(userDataRepository.recordSession(eq(100L), eq(SessionType.WORK), eq(25), any(LocalDateTime.class)))
                .thenReturn(10L);
        doReturn(scheduledFuture).when(scheduler)
                .schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));
        doThrow(new SQLException("DB error")).when(userDataRepository)
                .markSessionStopped(eq(100L), any(LocalDateTime.class), eq(10L));

        service.startPomodoro(100L, 25, 5);

        assertThrows(SQLException.class, () -> service.stopPomodoro(100L));
        verify(scheduledFuture).cancel(false);
    }


    @Test
    void stopPomodoro_whenMultipleChatsActive_isolatesSessionsByChatId() throws SQLException, TelegramApiException {
        ScheduledFuture<?> future1 = mock(ScheduledFuture.class);
        ScheduledFuture<?> future2 = mock(ScheduledFuture.class);

        when(userDataRepository.recordSession(eq(101L), eq(SessionType.WORK), eq(25), any())).thenReturn(1L);
        when(userDataRepository.recordSession(eq(102L), eq(SessionType.WORK), eq(30), any())).thenReturn(2L);
        doReturn(future1).when(scheduler).schedule(any(Runnable.class), eq(25L), eq(TimeUnit.MINUTES));
        doReturn(future2).when(scheduler).schedule(any(Runnable.class), eq(30L), eq(TimeUnit.MINUTES));

        service.startPomodoro(101L, 25, 5);
        service.startPomodoro(102L, 30, 10);

        service.stopPomodoro(101L);

        verify(future1).cancel(false);
        verify(future2, never()).cancel(anyBoolean());

        service.startPomodoro(102L, 30, 10);
        verify(telegramClient, times(4)).execute(messageCaptor.capture());
        assertEquals(BotMessages.TIMER_ALREADY_RUNNING, messageCaptor.getAllValues().get(3).getText());
    }


    @Test
    void saveUserSettings_whenCalled_delegatesToRepository() throws SQLException {
        service.saveUserSettings(100L, 25, 5);
        verify(userDataRepository).saveUserSettings(100L, new UserSettings(25, 5));
    }


    @Test
    void saveUserSettings_whenRepositoryThrowsSqlException_throwsSqlException() throws SQLException {
        doThrow(new SQLException("DB error")).when(userDataRepository)
                .saveUserSettings(100L, new UserSettings(25, 5));

        assertThrows(SQLException.class, () -> service.saveUserSettings(100L, 25, 5));
    }


    @Test
    void getUserSettings_whenCalled_returnsFromRepository() throws SQLException {
        UserSettings settings = new UserSettings(25, 5);
        when(userDataRepository.getUserSettings(100L)).thenReturn(settings);

        assertEquals(settings, service.getUserSettings(100L));
    }


    @Test
    void getUserSettings_whenRepositoryThrowsSqlException_throwsSqlException() throws SQLException {
        when(userDataRepository.getUserSettings(100L)).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> service.getUserSettings(100L));
    }


    @Test
    void getStatistics_whenCalled_returnsFromRepository() throws SQLException {
        UserStats stats = new UserStats(50, 10, 2, 2);
        when(userDataRepository.getStatistics(100L)).thenReturn(stats);

        assertEquals(stats, service.getStatistics(100L));
    }


    @Test
    void getStatistics_whenRepositoryThrowsSqlException_throwsSqlException() throws SQLException {
        when(userDataRepository.getStatistics(100L)).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> service.getStatistics(100L));
    }


    @Test
    void addAchievement_whenCalled_delegatesToRepository() throws SQLException {
        service.addAchievement(100L, "New");
        verify(userDataRepository).addAchievement(100L, "New");
    }


    @Test
    void addAchievement_whenRepositoryThrowsSqlException_throwsSqlException() throws SQLException {
        doThrow(new SQLException("DB error")).when(userDataRepository).addAchievement(100L, "New");

        assertThrows(SQLException.class, () -> service.addAchievement(100L, "New"));
    }


    @Test
    void getAchievements_whenCalled_returnsFromRepository() throws SQLException {
        List<Achievement> achievements = List.of(new Achievement(LocalDateTime.now(), "Done"));
        when(userDataRepository.getAchievements(100L)).thenReturn(achievements);

        assertEquals(achievements, service.getAchievements(100L));
    }


    @Test
    void getAchievements_whenRepositoryThrowsSqlException_throwsSqlException() throws SQLException {
        when(userDataRepository.getAchievements(100L)).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> service.getAchievements(100L));
    }


    @Test
    void exportStatistics_whenCalled_exportsSessionsFromRepository() throws SQLException, IOException {
        List<UserSession> sessions = List.of();
        File expectedFile = new File("stats.csv");
        when(userDataRepository.findAllSessions(100L)).thenReturn(sessions);
        when(csvExporter.exportSessions(100L, sessions)).thenReturn(expectedFile);

        assertEquals(expectedFile, service.exportStatistics(100L));
    }


    @Test
    void exportStatistics_whenRepositoryThrowsSqlException_throwsAndDoesNotExport() throws SQLException {
        when(userDataRepository.findAllSessions(100L)).thenThrow(new SQLException("DB error"));

        assertThrows(SQLException.class, () -> service.exportStatistics(100L));
        verifyNoInteractions(csvExporter);
    }


    @Test
    void exportStatistics_whenExporterThrowsIOException_throwsIOException() throws SQLException, IOException {
        List<UserSession> sessions = List.of();
        when(userDataRepository.findAllSessions(100L)).thenReturn(sessions);
        when(csvExporter.exportSessions(100L, sessions)).thenThrow(new IOException("Disk full"));

        assertThrows(IOException.class, () -> service.exportStatistics(100L));
    }
}
