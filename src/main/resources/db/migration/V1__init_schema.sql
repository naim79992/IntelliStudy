CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255),
    full_name VARCHAR(255),
    provider VARCHAR(50),
    provider_id VARCHAR(255),
    picture_url VARCHAR(500),
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    verification_token VARCHAR(255),
    created_at DATETIME(6),
    updated_at DATETIME(6)
);

CREATE TABLE IF NOT EXISTS refresh_token (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token VARCHAR(128) NOT NULL UNIQUE,
    family_id VARCHAR(64) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    expiry_date DATETIME(6) NOT NULL,
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_refresh_family (family_id)
);

CREATE TABLE IF NOT EXISTS conversation_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    session_id VARCHAR(255),
    feature VARCHAR(50),
    role VARCHAR(30),
    content LONGTEXT,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_conv_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS quiz_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    session_id VARCHAR(255),
    source_type VARCHAR(50),
    source_ref VARCHAR(500),
    quiz_json LONGTEXT,
    total_questions INT,
    score INT,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_quiz_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS summarize_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    session_id VARCHAR(255),
    input_text LONGTEXT,
    summary LONGTEXT,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_summary_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS translate_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    session_id VARCHAR(255),
    input_text LONGTEXT,
    translated_text LONGTEXT,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_translate_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
