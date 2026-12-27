CREATE TABLE IF NOT EXISTS study_workspaces (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_workspace_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS study_documents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    workspace_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    page_count INT NOT NULL,
    indexing_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    error_message VARCHAR(500),
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_doc_workspace FOREIGN KEY (workspace_id) REFERENCES study_workspaces(id) ON DELETE CASCADE,
    UNIQUE KEY uk_workspace_doc_hash (workspace_id, content_hash)
);

CREATE TABLE IF NOT EXISTS document_chunks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id BIGINT NOT NULL,
    chunk_index INT NOT NULL,
    page_number INT NOT NULL,
    content LONGTEXT NOT NULL,
    CONSTRAINT fk_chunk_doc FOREIGN KEY (document_id) REFERENCES study_documents(id) ON DELETE CASCADE,
    INDEX idx_chunk_doc (document_id),
    FULLTEXT INDEX ft_chunk_content (content)
);

CREATE TABLE IF NOT EXISTS outbox_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    aggregate_type VARCHAR(60) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    last_error VARCHAR(500),
    created_at DATETIME(6),
    updated_at DATETIME(6),
    INDEX idx_outbox_status (status, created_at)
);
