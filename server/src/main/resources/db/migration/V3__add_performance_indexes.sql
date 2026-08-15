-- Add performance indexes for frequently queried columns under high load

-- For fast lookup of draft submissions or checking latest submissions
CREATE INDEX IF NOT EXISTS idx_submissions_lookup ON submissions (student_id, problem_id, exam_id);

-- For quick retrieval of active sessions (e.g., during leaderboard generation)
CREATE INDEX IF NOT EXISTS idx_exam_sessions_lookup ON exam_sessions (exam_id, status);

-- For quick retrieval of violations linked to a session
CREATE INDEX IF NOT EXISTS idx_violations_session ON violations (session_id);
