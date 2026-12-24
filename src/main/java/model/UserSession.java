package model;

import java.time.LocalDateTime;

public record UserSession(
    long id,
    long chatId,
    SessionType type,
    int duration,
    LocalDateTime startAt,
    LocalDateTime stopAt,
    boolean completed
) {}
