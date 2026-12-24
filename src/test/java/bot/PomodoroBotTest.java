package bot;

import model.Achievement;
import model.UserSettings;
import model.UserStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.telegram.telegrambots.meta.api.methods.send.SendDocument;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.chat.Chat;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import service.PomodoroService;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PomodoroBotTest {

    @Mock
    private TelegramClient telegramClient;
    @Mock
    private PomodoroService pomodoroService;
    @Captor
    private ArgumentCaptor<SendMessage> messageCaptor;

    private PomodoroBot bot;


    @BeforeEach
    void setUp() {
        bot = new PomodoroBot(telegramClient, pomodoroService);
    }


    private Update createTextUpdate(long chatId, String text) {
        Chat chat = new Chat(chatId, "private");
        Message message = new Message();
        message.setChat(chat);
        message.setText(text);

        Update update = new Update();
        update.setUpdateId(1);
        update.setMessage(message);
        return update;
    }


    @Test
    void consume_whenStartCommand_sendsWelcomeText() throws TelegramApiException {
        bot.consume(createTextUpdate(100L, "/start"));

        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.WELCOME_TEXT, messageCaptor.getValue().getText());
        verifyNoInteractions(pomodoroService);
    }


    @Test
    void consume_whenStartPomoAndSettingsExist_startsPomodoro() throws SQLException {
        when(pomodoroService.getUserSettings(100L)).thenReturn(new UserSettings(25, 5));

        bot.consume(createTextUpdate(100L, "/start_pomo"));

        verify(pomodoroService).startPomodoro(100L, 25, 5);
    }


    @Test
    void consume_whenStartPomoAndSettingsMissing_promptsForWorkDuration() throws SQLException, TelegramApiException {
        when(pomodoroService.getUserSettings(100L)).thenReturn(null);

        bot.consume(createTextUpdate(100L, "/start_pomo"));

        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.missingSettingsPrompt(), messageCaptor.getValue().getText());
    }


    @Test
    void consume_whenSettingDurationWithInvalidInput_promptsValidationErrors() throws SQLException, TelegramApiException {
        when(pomodoroService.getUserSettings(100L)).thenReturn(null);

        bot.consume(createTextUpdate(100L, "/start_pomo"));
        bot.consume(createTextUpdate(100L, "abc"));
        bot.consume(createTextUpdate(100L, "0"));
        bot.consume(createTextUpdate(100L, "1001"));

        verify(telegramClient, times(4)).execute(messageCaptor.capture());
        List<SendMessage> sent = messageCaptor.getAllValues();
        assertEquals(BotMessages.promptDurationInvalid(1, 1000), sent.get(1).getText());
        assertEquals(BotMessages.promptDurationInvalid(1, 1000), sent.get(2).getText());
        assertEquals(BotMessages.promptDurationInvalid(1, 1000), sent.get(3).getText());
        verify(pomodoroService, never()).saveUserSettings(anyLong(), anyInt(), anyInt());
    }


    @Test
    void consume_whenSettingValidDurations_savesSettings() throws SQLException, TelegramApiException {
        when(pomodoroService.getUserSettings(100L)).thenReturn(null);

        bot.consume(createTextUpdate(100L, "/start_pomo"));
        bot.consume(createTextUpdate(100L, "30"));
        bot.consume(createTextUpdate(100L, "10"));

        verify(pomodoroService).saveUserSettings(100L, 30, 10);
        verify(telegramClient, times(3)).execute(messageCaptor.capture());
        List<SendMessage> sent = messageCaptor.getAllValues();
        assertEquals(BotMessages.promptRestDuration(), sent.get(1).getText());
        assertEquals(BotMessages.settingsSaved(30, 10), sent.get(2).getText());
    }


    @Test
    void consume_whenStopCommand_callsStopPomodoro() throws SQLException {
        bot.consume(createTextUpdate(100L, "/stop"));

        verify(pomodoroService).stopPomodoro(100L);
    }


    @Test
    void consume_whenTimeSettingsCancelled_resetsDialogState() throws TelegramApiException {
        bot.consume(createTextUpdate(100L, "/time_settings"));
        bot.consume(createTextUpdate(100L, "/cancel"));
        bot.consume(createTextUpdate(100L, "25"));

        verify(telegramClient, times(3)).execute(messageCaptor.capture());
        List<SendMessage> sent = messageCaptor.getAllValues();
        assertEquals(BotMessages.promptWorkDuration(), sent.get(0).getText());
        assertEquals(BotMessages.SETTINGS_CANCELLED, sent.get(1).getText());
        assertEquals(BotMessages.unknownCommand(), sent.get(2).getText());
        verifyNoInteractions(pomodoroService);
    }


    @Test
    void consume_whenStatsCommand_sendsFormattedStatistics() throws SQLException, TelegramApiException {
        UserStats stats = new UserStats(50, 10, 2, 2);
        when(pomodoroService.getStatistics(100L)).thenReturn(stats);

        bot.consume(createTextUpdate(100L, "/stats"));

        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.formatStatistics(stats), messageCaptor.getValue().getText());
    }


    @Test
    void consume_whenSetAchievementsValidText_addsAchievement() throws SQLException, TelegramApiException {
        bot.consume(createTextUpdate(100L, "/setAchievements"));
        bot.consume(createTextUpdate(100L, "Выучил Mockito"));

        verify(pomodoroService).addAchievement(100L, "Выучил Mockito");
        verify(telegramClient, times(2)).execute(messageCaptor.capture());
        List<SendMessage> sent = messageCaptor.getAllValues();
        assertEquals(BotMessages.promptAchievementText(), sent.get(0).getText());
        assertEquals(BotMessages.ACHIEVEMENT_SUCCESS, sent.get(1).getText());
    }


    @Test
    void consume_whenSetAchievementsReceivesCommandInsteadOfText_promptsTextExpected() throws TelegramApiException {
        bot.consume(createTextUpdate(100L, "/setAchievements"));
        bot.consume(createTextUpdate(100L, "/stats"));

        verify(telegramClient, times(2)).execute(messageCaptor.capture());
        List<SendMessage> sent = messageCaptor.getAllValues();
        assertEquals(BotMessages.promptAchievementText(), sent.get(0).getText());
        assertEquals(BotMessages.promptAchievementExpected(), sent.get(1).getText());
        verifyNoInteractions(pomodoroService);
    }


    @Test
    void consume_whenSetAchievementsCancelled_sendsCancelledMessage() throws TelegramApiException {
        bot.consume(createTextUpdate(100L, "/setAchievements"));
        bot.consume(createTextUpdate(100L, "/cancel"));

        verify(telegramClient, times(2)).execute(messageCaptor.capture());
        List<SendMessage> sent = messageCaptor.getAllValues();
        assertEquals(BotMessages.promptAchievementText(), sent.get(0).getText());
        assertEquals(BotMessages.ACHIEVEMENT_CANCELLED, sent.get(1).getText());
        verifyNoInteractions(pomodoroService);
    }


    @Test
    void consume_whenAchievementsCommand_sendsFormattedList() throws SQLException, TelegramApiException {
        List<Achievement> list = List.of(new Achievement(LocalDateTime.of(2026, 5, 1, 10, 0), "Тест"));
        when(pomodoroService.getAchievements(100L)).thenReturn(list);

        bot.consume(createTextUpdate(100L, "/achievements"));

        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.formatAchievements(list), messageCaptor.getValue().getText());
    }


    @Test
    void consume_whenExportStatsCommand_sendsDocument() throws SQLException, IOException, TelegramApiException {
        File tempFile = File.createTempFile("test_stats", ".csv");
        tempFile.deleteOnExit();
        when(pomodoroService.exportStatistics(100L)).thenReturn(tempFile);

        bot.consume(createTextUpdate(100L, "/export_stats"));

        ArgumentCaptor<SendDocument> captor = ArgumentCaptor.forClass(SendDocument.class);
        verify(telegramClient).execute(captor.capture());
        assertEquals("100", captor.getValue().getChatId());
        assertEquals(BotMessages.EXPORT_CAPTION, captor.getValue().getCaption());
    }


    @Test
    void consume_whenExportStatsThrowsIOException_sendsExportError() throws SQLException, IOException, TelegramApiException {
        when(pomodoroService.exportStatistics(100L)).thenThrow(new IOException("Disk full"));

        bot.consume(createTextUpdate(100L, "/export_stats"));

        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.EXPORT_ERROR, messageCaptor.getValue().getText());
    }


    @Test
    void consume_whenServiceThrowsSqlException_sendsDbError() throws SQLException, TelegramApiException {
        when(pomodoroService.getStatistics(100L)).thenThrow(new SQLException("DB down"));

        bot.consume(createTextUpdate(100L, "/stats"));

        verify(telegramClient).execute(messageCaptor.capture());
        assertEquals(BotMessages.DB_ERROR, messageCaptor.getValue().getText());
    }


    @Test
    void consume_whenSqlExceptionDuringDialog_sendsDbErrorAndResetsState() throws SQLException, TelegramApiException {
        doThrow(new SQLException("DB down")).when(pomodoroService).saveUserSettings(100L, 30, 10);

        bot.consume(createTextUpdate(100L, "/time_settings"));
        bot.consume(createTextUpdate(100L, "30"));
        bot.consume(createTextUpdate(100L, "10"));
        bot.consume(createTextUpdate(100L, "25"));

        verify(telegramClient, times(4)).execute(messageCaptor.capture());
        List<SendMessage> sent = messageCaptor.getAllValues();
        assertEquals(BotMessages.DB_ERROR, sent.get(2).getText());
        assertEquals(BotMessages.unknownCommand(), sent.get(3).getText());
    }


    @Test
    void consume_whenTelegramThrowsException_handlesGracefully() throws TelegramApiException {
        doThrow(new TelegramApiException("Network error")).when(telegramClient).execute(any(SendMessage.class));

        assertDoesNotThrow(() -> bot.consume(createTextUpdate(100L, "/start")));
    }
}
