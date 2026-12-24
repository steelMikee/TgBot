package repository;

import config.Config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ConnectionProvider {
    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;


    public ConnectionProvider(Config config) {
        this.dbUrl = config.dbUrl();
        this.dbUser = config.dbUser();
        this.dbPassword = config.dbPassword();
    }


    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }
}
