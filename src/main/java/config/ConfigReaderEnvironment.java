package config;

public class ConfigReaderEnvironment implements ConfigReader {
    @Override
    public Config read() {
        String token = System.getenv("BOT_API_TOKEN");
        String dbUrl = System.getenv("DB_URL");
        String dbUser = System.getenv("DB_USER");
        String dbPassword = System.getenv("DB_PASSWORD");

        return new Config(token, dbUrl, dbUser, dbPassword);
    }
}

