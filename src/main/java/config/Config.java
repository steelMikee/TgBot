package config;

public record Config(String botApiToken,
                     String dbUrl,
                     String dbUser,
                     String dbPassword) {
    public Config {
        if (botApiToken == null || botApiToken.isBlank()) {
            throw new IllegalArgumentException("Токен не задан!");
        }

        if (dbUrl == null || dbUrl.isBlank() || dbUser == null || dbUser.isBlank()
                || dbPassword == null || dbPassword.isBlank()) {
            throw new IllegalArgumentException("Параметры подключения к БД не обнаружены!");
        }
    }
}

