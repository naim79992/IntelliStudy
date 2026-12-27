ALTER TABLE summarize_history ADD COLUMN char_count INT;
ALTER TABLE translate_history ADD COLUMN source_lang VARCHAR(16) DEFAULT 'en';
ALTER TABLE translate_history ADD COLUMN target_lang VARCHAR(16) DEFAULT 'bn';
