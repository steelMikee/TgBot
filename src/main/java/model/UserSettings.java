package model;

public record UserSettings(int workDuration, int restDuration) {
    public UserSettings {
        if (workDuration <= 0) {
            throw new IllegalArgumentException("workDuration must be positive");
        }
        if (restDuration <= 0) {
            throw new IllegalArgumentException("restDuration must be positive");
        }
    }
}
