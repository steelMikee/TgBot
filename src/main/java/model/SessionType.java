package model;

public enum SessionType {
    WORK,
    REST;

    public static SessionType fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("SessionType cannot be null");
        }
        return SessionType.valueOf(value.trim().toUpperCase());
    }
}
