CREATE TABLE user_sessions (
    id SERIAL PRIMARY KEY,
    chat_id BIGINT NOT NULL,
    type VARCHAR(10) NOT NULL,
    duration INT NOT NULL,
    start_at TIMESTAMP NOT NULL,
    stop_at TIMESTAMP,
    completed BOOLEAN DEFAULT false
);

CREATE INDEX idx_user_sessions_perf
ON user_sessions (chat_id, completed)
INCLUDE (type, duration);
