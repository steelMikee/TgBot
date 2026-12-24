import bot.PomodoroBot;
import config.Config;
import config.ConfigReader;
import config.ConfigReaderEnvironment;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.ConnectionPool;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import repository.DataBaseUserDataRepository;
import repository.UserDataRepository;
import service.PomodoroService;
import service.PomodoroServiceImpl;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);


    public static void main(String[] args) throws Exception {
        ConfigReader configReader = new ConfigReaderEnvironment();
        Config config = configReader.read();
        String botToken = config.botApiToken();

        OkHttpClient customHttpClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30))
                .readTimeout(Duration.ofSeconds(75))
                .writeTimeout(Duration.ofSeconds(30))
                .connectionPool(new ConnectionPool(5, 1, TimeUnit.MINUTES))
                .retryOnConnectionFailure(true)
                .protocols(List.of(Protocol.HTTP_1_1))
                .build();

        TelegramClient telegramClient = new OkHttpTelegramClient(customHttpClient, botToken);
        UserDataRepository userDataRepository = new DataBaseUserDataRepository(config);
        PomodoroService pomodoroService = new PomodoroServiceImpl(userDataRepository, telegramClient);

        try (var botsApplication = new TelegramBotsLongPollingApplication()) {
            botsApplication.registerBot(botToken, new PomodoroBot(telegramClient, pomodoroService));
            log.info("Pomodoro Telegram Bot successfully started!");
            Thread.currentThread().join();
        }
    }
}


