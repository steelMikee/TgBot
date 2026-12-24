package model;

public record UserStats(
    long workMinutes,
    long restMinutes,
    long workCycles,
    long restCycles
) {}
