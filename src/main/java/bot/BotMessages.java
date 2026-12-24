package bot;

import java.time.format.DateTimeFormatter;

import model.Achievement;
import model.UserStats;

import java.util.List;

public final class BotMessages {

    private BotMessages() {
    }


    public static final String WELCOME_TEXT = """
            Привет! Я Pomodoro-бот для управления временем.
            
            Доступные команды:
            
            /start - приветствие и меню
            
            /start_pomo — запустить таймер с текущими настройками
            
            /stop — остановить текущий таймер
            
            /time_settings — изменить время работы и отдыха
            
            /stats — посмотреть статистику
            
            /setAchievements — добавить достижение
            
            /achievements — список достижений
            
            /export_stats — выгрузить статистику в CSV
            
            Нажмите команду /time_settings что бы задать время Работы и Отдыха или используйте сохранённые настройки.
            """;

    public static final String TIMER_ALREADY_RUNNING = "Таймер Pomodoro уже запущен.";
    public static final String NO_ACTIVE_TIMER = "Нет активного таймера для остановки.";
    public static final String TIMER_STOPPED = "Pomodoro остановлен!";
    public static final String SETTINGS_CANCELLED = "Настройка времени отменена.";
    public static final String ACHIEVEMENT_CANCELLED = "Добавление достижения отменено.";
    public static final String ACHIEVEMENT_SUCCESS = "Достижение успешно добавлено";
    public static final String DB_ERROR = "Произошла ошибка при обращении к базе данных. Попробуйте позже.";
    public static final String UNKNOWN_ERROR = "Произошла непредвиденная ошибка. Попробуйте позже.";
    public static final String EXPORT_ERROR = "Ошибка при формировании файла статистики.";
    public static final String EXPORT_CAPTION = "Ваша статистика сессий в формате CSV.";

    private static final DateTimeFormatter ACHIEVEMENT_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");


    public static String workPeriodStarted(int minutes) {
        return "Начинается рабочий период (" + minutes + " мин).";
    }


    public static String restPeriodStarted(int minutes) {
        return "Период отдыха (" + minutes + " мин) начался.";
    }


    public static String restPeriodEnded() {
        return "Период отдыха закончился!";
    }


    public static String timeToRest() {
        return "Пора отдыхать!";
    }


    public static String settingsSaved(int work, int rest) {
        return String.format("Настройки сохранены: Работа — %d мин, Отдых — %d мин.\nТеперь можете нажать /start_pomo для запуска.", work, rest);
    }


    public static String promptWorkDuration() {
        return "Введите длительность РАБОТЫ в минутах (целое число, например: 25) или /cancel для отмены:";
    }


    public static String promptRestDuration() {
        return "Отлично! Теперь введите длительность ОТДЫХА в минутах (целое число) или \n /cancel для отмены:";
    }


    public static String promptAchievementText() {
        return "Напишите текст вашего достижения (или отправьте /cancel для отмены):";
    }


    public static String promptAchievementExpected() {
        return "Сейчас ожидается текст достижения. Введите текст или нажмите /cancel для отмены.";
    }


    public static String promptDurationInvalid(int min, int max) {
        return String.format("Пожалуйста, введите целое число от %d до %d (или /cancel):", min, max);
    }


    public static String promptDurationReenterWork() {
        return "Произошел сбой. Введите длительность РАБОТЫ заново:";
    }


    public static String missingSettingsPrompt() {
        return "Сначала нужно задать время! Введите длительность РАБОТЫ в минутах:";
    }


    public static String unknownCommand() {
        return "Неизвестная команда.\nДоступные команды: \n\n /start \n\n /start_pomo \n\n /stop \n\n /time_settings"
                + " \n\n /stats \n\n /setAchievements \n\n /achievements \n\n /export_stats.";
    }


    public static String formatStatistics(UserStats stats) {
        return "Статистика:\n" +
                "• Рабочее время: " + stats.workMinutes() + " мин\n" +
                "• Отдых: " + stats.restMinutes() + " мин\n" +
                "• Рабочих циклов: " + stats.workCycles() + "\n" +
                "• Циклов отдыха: " + stats.restCycles();
    }


    public static String formatAchievements(List<Achievement> achievements) {
        StringBuilder sb = new StringBuilder();
        for (Achievement achievement : achievements) {
            String formattedDate = (achievement.dateTime() != null)
                    ? achievement.dateTime().format(ACHIEVEMENT_DATE_FORMATTER)
                    : "Дата не указана";

            sb.append(formattedDate)
                    .append("\n")
                    .append(achievement.text())
                    .append("\n\n");
        }
        return "Все Ваши Достижения:\n\n" + sb;
    }
}
