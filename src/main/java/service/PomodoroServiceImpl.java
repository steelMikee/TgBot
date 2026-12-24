package service;

import bot.BotMessages;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import model.Achievement;
import model.SessionType;
import model.UserSession;
import model.UserSettings;
import model.UserStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import repository.UserDataRepository;

public class PomodoroServiceImpl implements PomodoroService {

    private static final Logger log = LoggerFactory.getLogger(PomodoroServiceImpl.class);

    private final UserDataRepository userDataRepository;
    private final TelegramClient telegramClient;
    private final CsvExporter csvExporter;

    private final ScheduledExecutorService scheduler;
    private final Map<Long, UserTimerSession> activeTimers = new ConcurrentHashMap<>();


    private static class UserTimerSession {
        final List<ScheduledFuture<?>> scheduledTasks = new CopyOnWriteArrayList<>();
        final AtomicLong currentSessionId = new AtomicLong();
        final AtomicReference<SessionType> currentType = new AtomicReference<>(SessionType.WORK);
    }


    public PomodoroServiceImpl(UserDataRepository userDataRepository, TelegramClient telegramClient) {
        this(userDataRepository, telegramClient, new CsvExporter(), Executors.newScheduledThreadPool(2));
    }


    public PomodoroServiceImpl(UserDataRepository userDataRepository,
                               TelegramClient telegramClient,
                               CsvExporter csvExporter,
                               ScheduledExecutorService scheduler) {
        this.userDataRepository = userDataRepository;
        this.telegramClient = telegramClient;
        this.csvExporter = csvExporter;
        this.scheduler = scheduler;
    }


    @Override
    public void startPomodoro(long chatId, int workDuration, int restDuration) throws SQLException {
        if (activeTimers.containsKey(chatId)) {
            sendMessage(chatId, BotMessages.TIMER_ALREADY_RUNNING);
            return;
        }

        UserTimerSession session = new UserTimerSession();
        long workSessionId = userDataRepository.recordSession(chatId, SessionType.WORK, workDuration, LocalDateTime.now());
        session.currentSessionId.set(workSessionId);
        session.currentType.set(SessionType.WORK);
        activeTimers.put(chatId, session);

        sendMessage(chatId, BotMessages.workPeriodStarted(workDuration));

        ScheduledFuture<?> workTask = scheduler.schedule(() -> {
            try {
                userDataRepository.completeSession(workSessionId, chatId, SessionType.WORK, LocalDateTime.now());
                sendMessage(chatId, BotMessages.timeToRest());

                long restSessionId = userDataRepository.recordSession(chatId, SessionType.REST, restDuration, LocalDateTime.now());
                session.currentSessionId.set(restSessionId);
                session.currentType.set(SessionType.REST);

                sendMessage(chatId, BotMessages.restPeriodStarted(restDuration));

                ScheduledFuture<?> restTask = scheduler.schedule(() -> {
                    try {
                        userDataRepository.completeSession(restSessionId, chatId, SessionType.REST, LocalDateTime.now());
                        sendMessage(chatId, BotMessages.restPeriodEnded());
                        sendMessageWithMotivationalImage(chatId);
                        activeTimers.remove(chatId);
                    } catch (Exception e) {
                        log.error("Ошибка при завершении отдыха для chatId={}", chatId, e);
                    }
                }, restDuration, TimeUnit.MINUTES);

                session.scheduledTasks.add(restTask);
            } catch (Exception e) {
                log.error("Ошибка при завершении рабочего периода для chatId={}", chatId, e);
            }
        }, workDuration, TimeUnit.MINUTES);

        session.scheduledTasks.add(workTask);
    }


    @Override
    public void stopPomodoro(long chatId) throws SQLException {
        UserTimerSession session = activeTimers.remove(chatId);
        if (session != null) {
            for (ScheduledFuture<?> future : session.scheduledTasks) {
                future.cancel(false);
            }
            sendMessage(chatId, BotMessages.TIMER_STOPPED);

            long currentSessionId = session.currentSessionId.get();
            if (currentSessionId > 0) {
                userDataRepository.markSessionStopped(chatId, LocalDateTime.now(), currentSessionId);
            }
        } else {
            sendMessage(chatId, BotMessages.NO_ACTIVE_TIMER);
        }
    }


    @Override
    public UserStats getStatistics(long chatId) throws SQLException {
        return userDataRepository.getStatistics(chatId);
    }


    @Override
    public void addAchievement(long chatId, String messageText) throws SQLException {
        userDataRepository.addAchievement(chatId, messageText);
    }


    @Override
    public List<Achievement> getAchievements(long chatId) throws SQLException {
        return userDataRepository.getAchievements(chatId);
    }


    @Override
    public File exportStatistics(long chatId) throws SQLException, IOException {
        List<UserSession> sessions = userDataRepository.findAllSessions(chatId);
        return csvExporter.exportSessions(chatId, sessions);
    }


    @Override
    public void saveUserSettings(long chatId, int workDuration, int restDuration) throws SQLException {
        userDataRepository.saveUserSettings(chatId, new UserSettings(workDuration, restDuration));
    }


    @Override
    public UserSettings getUserSettings(long chatId) throws SQLException {
        return userDataRepository.getUserSettings(chatId);
    }


    private void sendMessage(long chatId, String text) {
        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build();
        try {
            telegramClient.execute(message);
        } catch (TelegramApiException e) {
            log.error("Не удалось отправить сообщение пользователю chatId={}", chatId, e);
        }
    }


    private void sendMessageWithMotivationalImage(long chatId) {
        String resourceFileName = "MagicalWorkCat.jpg";
        try (InputStream imageStream = getClass().getClassLoader().getResourceAsStream(resourceFileName)) {
            if (imageStream == null) {
                log.warn("Файл {} не найден в resources", resourceFileName);
                return;
            }

            InputFile photo = new InputFile(imageStream, resourceFileName);
            SendPhoto message = SendPhoto.builder()
                    .chatId(chatId)
                    .photo(photo)
                    .caption("Время поработать! ⏳\uD83D\uDEE0❗️")
                    .parseMode("HTML")
                    .build();

            telegramClient.execute(message);
        } catch (Exception e) {
            log.error("Не удалось отправить мотивационное изображение пользователю chatId={}", chatId, e);
        }
    }
}

