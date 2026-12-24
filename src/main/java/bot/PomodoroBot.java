package bot;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import model.Achievement;
import model.UserSettings;
import model.UserStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendDocument;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import service.PomodoroService;

public class PomodoroBot implements LongPollingSingleThreadUpdateConsumer {

    private static final Logger log = LoggerFactory.getLogger(PomodoroBot.class);


    private enum UserState {
        DEFAULT,
        WAITING_FOR_ACHIEVEMENT,
        WAITING_FOR_WORK_DURATION,
        WAITING_FOR_REST_DURATION
    }


    private final TelegramClient telegramClient;
    private final PomodoroService pomodoroService;

    private final Map<Long, UserState> userStates = new ConcurrentHashMap<>();
    private final Map<Long, Integer> tempWorkDurations = new ConcurrentHashMap<>();

    private static final int MIN_DURATION_MINUTES = 1;
    private static final int MAX_DURATION_MINUTES = 1000;


    public PomodoroBot(TelegramClient telegramClient, PomodoroService pomodoroService) {
        this.telegramClient = telegramClient;
        this.pomodoroService = pomodoroService;
    }


    @Override
    public void consume(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            log.debug("Update не содержит текста: {}", update.getUpdateId());
            return;
        }

        String messageText = update.getMessage().getText().trim();
        long chatId = update.getMessage().getChatId();

        try {
            UserState currentState = userStates.getOrDefault(chatId, UserState.DEFAULT);
            switch (currentState) {
                case WAITING_FOR_ACHIEVEMENT -> handleAchievementInput(chatId, messageText);
                case WAITING_FOR_WORK_DURATION -> handleWorkDurationInput(chatId, messageText);
                case WAITING_FOR_REST_DURATION -> handleRestDurationInput(chatId, messageText);
                case DEFAULT -> handleCommand(chatId, messageText);
            }
        } catch (SQLException e) {
            log.error("Ошибка базы данных при обработке команды для chatId={}", chatId, e);
            resetUserState(chatId);
            sendTextMessage(chatId, BotMessages.DB_ERROR);
        } catch (Exception e) {
            log.error("Непредвиденная ошибка при обработке сообщения для chatId={}", chatId, e);
            sendTextMessage(chatId, BotMessages.UNKNOWN_ERROR);
        }
    }


    private void handleCommand(long chatId, String messageText) throws SQLException {
        switch (messageText) {
            case "/start" -> handleStart(chatId);
            case "/start_pomo" -> handleStartPomo(chatId);
            case "/stop" -> handleStop(chatId);
            case "/time_settings" -> handleTimeSettings(chatId);
            case "/stats" -> handleStats(chatId);
            case "/setAchievements" -> handleSetAchievements(chatId);
            case "/achievements" -> handleAchievements(chatId);
            case "/export_stats" -> handleExportStats(chatId);
            default -> sendTextMessage(chatId, BotMessages.unknownCommand());
        }
    }


    private void handleStart(long chatId) {
        resetUserState(chatId);
        sendTextMessage(chatId, BotMessages.WELCOME_TEXT);
    }


    private void handleTimeSettings(long chatId) {
        userStates.put(chatId, UserState.WAITING_FOR_WORK_DURATION);
        sendTextMessage(chatId, BotMessages.promptWorkDuration());
    }


    private void handleStartPomo(long chatId) throws SQLException {
        UserSettings settings = pomodoroService.getUserSettings(chatId);
        if (settings == null) {
            userStates.put(chatId, UserState.WAITING_FOR_WORK_DURATION);
            sendTextMessage(chatId, BotMessages.missingSettingsPrompt());
            return;
        }
        pomodoroService.startPomodoro(chatId, settings.workDuration(), settings.restDuration());
    }


    private void handleStop(long chatId) throws SQLException {
        pomodoroService.stopPomodoro(chatId);
    }


    private void handleStats(long chatId) throws SQLException {
        UserStats stats = pomodoroService.getStatistics(chatId);
        sendTextMessage(chatId, BotMessages.formatStatistics(stats));
    }


    private void handleSetAchievements(long chatId) {
        userStates.put(chatId, UserState.WAITING_FOR_ACHIEVEMENT);
        sendTextMessage(chatId, BotMessages.promptAchievementText());
    }


    private void handleAchievements(long chatId) throws SQLException {
        List<Achievement> achievements = pomodoroService.getAchievements(chatId);
        sendTextMessage(chatId, BotMessages.formatAchievements(achievements));
    }


    private void handleExportStats(long chatId) {
        File csvFile = null;
        try {
            csvFile = pomodoroService.exportStatistics(chatId);
            sendDocumentMessage(chatId, csvFile);
        } catch (IOException | SQLException e) {
            log.error("Ошибка при экспорте файла статистики для chatId={}", chatId, e);
            sendTextMessage(chatId, BotMessages.EXPORT_ERROR);
        } finally {
            if (csvFile != null) {
                try {
                    Files.deleteIfExists(csvFile.toPath());
                } catch (IOException e) {
                    log.warn("Не удалось удалить временный CSV файл: {}", csvFile.getAbsolutePath(), e);
                }
            }
        }
    }


    private void handleAchievementInput(long chatId, String messageText) throws SQLException {
        if (messageText.equalsIgnoreCase("/cancel")) {
            resetUserState(chatId);
            sendTextMessage(chatId, BotMessages.ACHIEVEMENT_CANCELLED);
            return;
        }

        if (messageText.startsWith("/")) {
            sendTextMessage(chatId, BotMessages.promptAchievementExpected());
            return;
        }

        pomodoroService.addAchievement(chatId, messageText);
        resetUserState(chatId);
        sendTextMessage(chatId, BotMessages.ACHIEVEMENT_SUCCESS);
    }


    private void handleWorkDurationInput(long chatId, String text) {
        Integer workMinutes = parseDurationOrCancel(chatId, text);
        if (workMinutes == null) {
            return;
        }

        tempWorkDurations.put(chatId, workMinutes);
        userStates.put(chatId, UserState.WAITING_FOR_REST_DURATION);
        sendTextMessage(chatId, BotMessages.promptRestDuration());
    }


    private void handleRestDurationInput(long chatId, String text) throws SQLException {
        Integer restMinutes = parseDurationOrCancel(chatId, text);
        if (restMinutes == null) {
            return;
        }

        Integer workMinutes = tempWorkDurations.get(chatId);
        if (workMinutes == null) {
            userStates.put(chatId, UserState.WAITING_FOR_WORK_DURATION);
            sendTextMessage(chatId, BotMessages.promptDurationReenterWork());
            return;
        }

        pomodoroService.saveUserSettings(chatId, workMinutes, restMinutes);
        resetUserState(chatId);
        sendTextMessage(chatId, BotMessages.settingsSaved(workMinutes, restMinutes));
    }


    private Integer parseDurationOrCancel(long chatId, String text) {
        if (text.equalsIgnoreCase("/cancel")) {
            resetUserState(chatId);
            sendTextMessage(chatId, BotMessages.SETTINGS_CANCELLED);
            return null;
        }

        Integer minutes = parsePositiveInt(text);
        if (minutes == null || minutes < MIN_DURATION_MINUTES || minutes > MAX_DURATION_MINUTES) {
            sendTextMessage(chatId, BotMessages.promptDurationInvalid(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES));
            return null;
        }
        return minutes;
    }


    private Integer parsePositiveInt(String text) {
        try {
            int value = Integer.parseInt(text);
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }


    private void resetUserState(long chatId) {
        userStates.remove(chatId);
        tempWorkDurations.remove(chatId);
    }


    private void sendTextMessage(long chatId, String text) {
        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build();
        try {
            telegramClient.execute(message);
        } catch (TelegramApiException e) {
            log.error("Ошибка при отправке текстового сообщения для chatId={}", chatId, e);
        }
    }


    private void sendDocumentMessage(long chatId, File file) {
        SendDocument sendDocument = SendDocument.builder()
                .chatId(chatId)
                .document(new InputFile(file))
                .caption(BotMessages.EXPORT_CAPTION)
                .build();
        try {
            telegramClient.execute(sendDocument);
        } catch (TelegramApiException e) {
            log.error("Ошибка при отправке документа для chatId={}", chatId, e);
        }
    }
}
