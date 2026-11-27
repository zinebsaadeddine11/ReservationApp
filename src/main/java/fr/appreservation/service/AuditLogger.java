package fr.appreservation.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;

public final class AuditLogger {
    private static final Object LOCK = new Object();

    private AuditLogger() {}

    public static void record(String user, String operation, String result) throws IOException {
        String path = System.getProperty("app.logs.path", "logs.txt");
        String line = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(OffsetDateTime.now()) + " | "
                + clean(user) + " | " + clean(operation) + " | " + clean(result) + System.lineSeparator();
        synchronized (LOCK) {
            Files.writeString(Path.of(path), line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
        }
    }

    private static String clean(String value) {
        if (value == null || value.isBlank()) return "-";
        return value.replace('\r', ' ').replace('\n', ' ').replace('|', '/');
    }
}
