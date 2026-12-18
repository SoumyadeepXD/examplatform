ALTER TABLE problems
    ADD COLUMN question_type VARCHAR(20) NOT NULL DEFAULT 'CODING',
    ADD COLUMN max_marks INT NOT NULL DEFAULT 100,
    ADD COLUMN options_json TEXT,
    ADD COLUMN correct_option VARCHAR(50),
    ADD COLUMN word_limit INT,
    ADD COLUMN rubric TEXT;

ALTER TABLE submissions
    ADD COLUMN grading_status VARCHAR(20) NOT NULL DEFAULT 'AUTO_GRADED',
    ADD COLUMN teacher_feedback TEXT,
    ADD COLUMN graded_at TIMESTAMP;
