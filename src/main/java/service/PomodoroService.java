package service;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import model.Achievement;
import model.UserSettings;
import model.UserStats;

public interface PomodoroService {

    void startPomodoro(long chatId, int workDuration, int restDuration) throws SQLException;

    void stopPomodoro(long chatId) throws SQLException;

    UserStats getStatistics(long chatId) throws SQLException;

    void addAchievement(long chatId, String messageText) throws SQLException;

    List<Achievement> getAchievements(long chatId) throws SQLException;

    File exportStatistics(long chatId) throws SQLException, IOException;

    void saveUserSettings(long chatId, int workDuration, int restDuration) throws SQLException;

    UserSettings getUserSettings(long chatId) throws SQLException;
}



