CREATE TABLE user_achievements (
id SERIAL PRIMARY KEY,
chat_id BIGINT NOT NULL,
text_achievements TEXT,
date_time TIMESTAMP
);
