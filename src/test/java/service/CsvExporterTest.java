package service;

import model.SessionType;
import model.UserSession;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvExporterTest {

    @Test
    void exportSessions_whenSessionsProvided_createsNonEmptyCsvFile() throws IOException {
        LocalDateTime now = LocalDateTime.now();
        List<UserSession> sessions = List.of(
            new UserSession(1L, 1L, SessionType.WORK, 25, now, now.plusMinutes(25), true)
        );

        CsvExporter exporter = new CsvExporter();
        File file = exporter.exportSessions(1L, sessions);
        try {
            assertNotNull(file);
            assertTrue(file.exists());
            assertTrue(file.length() > 0);
        } finally {
            if (file != null) {
                Files.deleteIfExists(file.toPath());
            }
        }
    }
}

