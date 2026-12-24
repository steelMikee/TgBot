package config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {

    @Test
    void constructor_whenValidParams_createsConfig() {
        Config config = new Config("token", "jdbc:postgresql://localhost:5432/db", "user", "pass");
        assertEquals("token", config.botApiToken());
        assertEquals("jdbc:postgresql://localhost:5432/db", config.dbUrl());
        assertEquals("user", config.dbUser());
        assertEquals("pass", config.dbPassword());
    }


    @Test
    void constructor_whenTokenInvalid_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                new Config("", "jdbc:postgresql://localhost:5432/db", "user", "pass")
        );
        assertThrows(IllegalArgumentException.class, () ->
                new Config(null, "jdbc:postgresql://localhost:5432/db", "user", "pass")
        );
    }


    @Test
    void constructor_whenDbParamsInvalid_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                new Config("token", "", "user", "pass")
        );
        assertThrows(IllegalArgumentException.class, () ->
                new Config("token", "url", "", "pass")
        );
        assertThrows(IllegalArgumentException.class, () ->
                new Config("token", "url", "user", null)
        );
    }
}
