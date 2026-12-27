CREATE TABLE IF NOT EXISTS concept_mastery (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    workspace_id BIGINT NOT NULL,
    concept_label VARCHAR(200) NOT NULL,
    mastery_score DOUBLE NOT NULL DEFAULT 0.0,
    attempts INT NOT NULL DEFAULT 0,
    correct_count INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'WEAK',
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_mastery_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_mastery_ws FOREIGN KEY (workspace_id) REFERENCES study_workspaces(id) ON DELETE CASCADE,
    UNIQUE KEY uk_user_ws_concept (user_id, workspace_id, concept_label)
);

CREATE TABLE IF NOT EXISTS flashcards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    workspace_id BIGINT NOT NULL,
    concept_label VARCHAR(200) NOT NULL,
    front TEXT NOT NULL,
    back TEXT NOT NULL,
    ease_factor DOUBLE NOT NULL DEFAULT 2.5,
    interval_days INT NOT NULL DEFAULT 1,
    repetitions INT NOT NULL DEFAULT 0,
    next_review_at DATETIME(6) NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_flashcard_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_flashcard_ws FOREIGN KEY (workspace_id) REFERENCES study_workspaces(id) ON DELETE CASCADE,
    INDEX idx_flashcard_due (user_id, next_review_at)
);
