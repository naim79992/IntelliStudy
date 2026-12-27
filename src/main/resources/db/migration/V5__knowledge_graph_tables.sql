CREATE TABLE IF NOT EXISTS knowledge_nodes (
    id VARCHAR(255) PRIMARY KEY,
    doc_id VARCHAR(100) NOT NULL,
    label VARCHAR(255) NOT NULL,
    type VARCHAR(50) NOT NULL,
    frequency INT NOT NULL DEFAULT 1,
    INDEX idx_knode_doc (doc_id)
);

CREATE TABLE IF NOT EXISTS knowledge_edges (
    from_id VARCHAR(255) NOT NULL,
    to_id VARCHAR(255) NOT NULL,
    doc_id VARCHAR(100) NOT NULL,
    relation VARCHAR(120) NOT NULL,
    weight INT NOT NULL DEFAULT 1,
    PRIMARY KEY (from_id, to_id, doc_id),
    INDEX idx_kedge_doc (doc_id)
);
