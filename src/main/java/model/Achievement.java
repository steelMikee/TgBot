package model;

import java.time.LocalDateTime;

public record Achievement(
    LocalDateTime dateTime,
    String text
) {}
