CREATE TABLE user_settings (
    chat_id BIGINT PRIMARY KEY,
    work_duration INT NOT NULL DEFAULT 25,
    rest_duration INT NOT NULL DEFAULT 5
);
