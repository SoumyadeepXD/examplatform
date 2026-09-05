CREATE INDEX IF NOT EXISTS idx_submissions_lookup ON submissions (student_id, problem_id, exam_id);
CREATE INDEX IF NOT EXISTS idx_exam_sessions_lookup ON exam_sessions (exam_id, status);
CREATE INDEX IF NOT EXISTS idx_violations_session ON violations (session_id);

