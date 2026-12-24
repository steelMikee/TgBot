package service;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import model.UserSession;

public class CsvExporter {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String CSV_HEADER = "id,chat_id,type,duration,start_at,stop_at,completed";
    private static final Path STATS_DIRECTORY = Paths.get("data", "stats");


    public File exportSessions(long chatId, List<UserSession> sessions) throws IOException {
        Files.createDirectories(STATS_DIRECTORY);
        Path filePath = STATS_DIRECTORY.resolve("stats_" + chatId + ".csv");

        try (BufferedWriter writer = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            writer.write(CSV_HEADER);
            writer.newLine();

            for (UserSession session : sessions) {
                String startAt = formatDateTime(session.startAt());
                String stopAt = formatDateTime(session.stopAt());

                String line = String.format("%d,%d,%s,%d,%s,%s,%b",
                        session.id(),
                        session.chatId(),
                        escapeCsv(session.type().name()),
                        session.duration(),
                        startAt,
                        stopAt,
                        session.completed()
                );

                writer.write(line);
                writer.newLine();
            }
        }

        return filePath.toFile();
    }


    private String formatDateTime(LocalDateTime dateTime) {
        return (dateTime != null) ? dateTime.format(DATE_TIME_FORMATTER) : "";
    }


    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
