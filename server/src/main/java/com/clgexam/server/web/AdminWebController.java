package com.clgexam.server.web;

import com.clgexam.common.dto.admin.CreateExamRequest;
import com.clgexam.common.dto.admin.CreateProblemRequest;
import com.clgexam.common.model.QuestionType;
import com.clgexam.common.model.Verdict;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.repository.ExamEnrollmentRepository;
import com.clgexam.server.repository.ExamRepository;
import com.clgexam.server.repository.ExamSessionRepository;
import com.clgexam.server.repository.ProblemRepository;
import com.clgexam.server.repository.StudentRepository;
import com.clgexam.server.repository.SubmissionRepository;
import com.clgexam.server.repository.TestCaseRepository;
import com.clgexam.server.repository.ViolationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.clgexam.server.service.AdminService;
import com.clgexam.server.service.LeaderboardService;
import com.clgexam.server.web.error.NotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ModelAttribute;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class AdminWebController {

    private final ExamRepository examRepository;
    private final ProblemRepository problemRepository;
    private final ExamEnrollmentRepository examEnrollmentRepository;
    private final ExamSessionRepository examSessionRepository;
    private final ViolationRepository violationRepository;
    private final com.clgexam.server.repository.ViolationFootageRepository violationFootageRepository;
    private final StudentRepository studentRepository;
    private final TestCaseRepository testCaseRepository;
    private final SubmissionRepository submissionRepository;
    private final AdminService adminService;
    private final LeaderboardService leaderboardService;
    private final ObjectMapper objectMapper;

    public AdminWebController(ExamRepository examRepository,
                              ProblemRepository problemRepository,
                              ExamEnrollmentRepository examEnrollmentRepository,
                              ExamSessionRepository examSessionRepository,
                              ViolationRepository violationRepository,
                              com.clgexam.server.repository.ViolationFootageRepository violationFootageRepository,
                              StudentRepository studentRepository,
                              TestCaseRepository testCaseRepository,
                              SubmissionRepository submissionRepository,
                              AdminService adminService,
                              LeaderboardService leaderboardService,
                              ObjectMapper objectMapper) {
        this.examRepository = examRepository;
        this.problemRepository = problemRepository;
        this.examEnrollmentRepository = examEnrollmentRepository;
        this.examSessionRepository = examSessionRepository;
        this.violationRepository = violationRepository;
        this.violationFootageRepository = violationFootageRepository;
        this.studentRepository = studentRepository;
        this.testCaseRepository = testCaseRepository;
        this.submissionRepository = submissionRepository;
        this.adminService = adminService;
        this.leaderboardService = leaderboardService;
        this.objectMapper = objectMapper;
    }

    @Value("${app.institution.name:IEM-UEM}")
    private String institutionName;

    @ModelAttribute("institutionName")
    public String getInstitutionName() {
        return institutionName;
    }

    @GetMapping("/admin/login")
    public String login() {
        return "admin/login";
    }

    @GetMapping("/admin/exams")
    public String listExams(Model model) {
        model.addAttribute("exams", examRepository.findAll());
        return "admin/exams";
    }

    @PostMapping("/admin/exams")
    public String createExam(
            @RequestParam String title,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam int durationMinutes) {
        adminService.createExam(new CreateExamRequest(title, startTime, endTime, durationMinutes));
        return "redirect:/admin/exams";
    }

    @GetMapping("/admin/exams/{examId}")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public String examDetail(@PathVariable Long examId, Model model) {
        ExamEntity exam = examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("Exam not found: " + examId));
        
        List<ProblemEntity> problems = problemRepository.findByExam_Id(examId);
        Map<Long, List<com.clgexam.server.domain.TestCaseEntity>> problemTestCases = new HashMap<>();
        for (ProblemEntity problem : problems) {
            problemTestCases.put(problem.getId(), testCaseRepository.findByProblem_IdOrderByIdAsc(problem.getId()));
        }

        var violations = violationRepository.findByExamId(examId);
        Map<Long, com.clgexam.server.domain.ViolationFootageEntity> violationFootageMap = new HashMap<>();
        for (var v : violations) {
            violationFootageRepository.findByViolation_Id(v.getId()).ifPresent(footage -> violationFootageMap.put(v.getId(), footage));
        }

        model.addAttribute("exam", exam);
        model.addAttribute("problems", problems);
        model.addAttribute("testCasesMap", problemTestCases);
        model.addAttribute("enrollments", examEnrollmentRepository.findByExam_Id(examId));
        model.addAttribute("sessions", examSessionRepository.findByExam_Id(examId));
        model.addAttribute("violations", violations);
        model.addAttribute("violationFootageMap", violationFootageMap);
        model.addAttribute("submissions", submissionRepository.findByExam_IdAndVerdictNotOrderBySubmittedAtDesc(examId, Verdict.DRAFT));
        
        try {
            model.addAttribute("leaderboard", leaderboardService.getLeaderboard(examId));
        } catch (Exception e) {
            model.addAttribute("leaderboard", new ArrayList<>());
        }

        return "admin/exam_detail";
    }

    @GetMapping("/admin/violations/{violationId}/footage")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> getViolationFootage(@PathVariable Long violationId) {
        var footage = violationFootageRepository.findByViolation_Id(violationId)
                .orElseThrow(() -> new NotFoundException("Footage not found for violation: " + violationId));

        java.io.File file = new java.io.File(footage.getFilePath());
        if (!file.exists()) {
            throw new NotFoundException("Footage file missing on server disk: " + footage.getFilePath());
        }

        org.springframework.core.io.Resource resource = new org.springframework.core.io.FileSystemResource(file);
        String contentType = "video/mp4";
        if (file.getName().endsWith(".avi")) {
            contentType = "video/x-msvideo";
        } else if (file.getName().endsWith(".webm")) {
            contentType = "video/webm";
        }

        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, contentType)
                .body(resource);
    }

    @GetMapping("/admin/exams/{examId}/sessions-fragment")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public String sessionsFragment(@PathVariable Long examId, Model model) {
        model.addAttribute("sessions", examSessionRepository.findByExam_Id(examId));
        return "admin/exam_detail :: sessionsTableBody";
    }

    @PostMapping("/admin/exams/{examId}/problems")
    public String createProblem(
            @PathVariable Long examId,
            @RequestParam String title,
            @RequestParam String statement,
            @RequestParam(required = false) String constraints,
            @RequestParam(defaultValue = "CODING") QuestionType questionType,
            @RequestParam(required = false) Integer maxMarks,
            @RequestParam(required = false) String optionsText,
            @RequestParam(required = false) String correctOption,
            @RequestParam(required = false) Integer wordLimit,
            @RequestParam(required = false) String rubric,
            @RequestParam(required = false) String starterCodeJava,
            @RequestParam(required = false) String starterCodeCpp,
            @RequestParam(required = false) String starterCodePython,
            @RequestParam(defaultValue = "2000") int timeLimitMs,
            @RequestParam(defaultValue = "256") int memoryLimitMb) {
        String optionsJson = null;
        if (questionType == QuestionType.MCQ && optionsText != null && !optionsText.isBlank()) {
            List<String> opts = java.util.Arrays.stream(optionsText.split("\\R"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            try {
                optionsJson = objectMapper.writeValueAsString(opts);
            } catch (Exception ignored) {
            }
        }
        adminService.createProblem(examId, new CreateProblemRequest(
                title, statement, constraints,
                starterCodeJava, starterCodeCpp, starterCodePython,
                timeLimitMs, memoryLimitMb,
                questionType, maxMarks, optionsJson, correctOption, wordLimit, rubric
        ));
        return "redirect:/admin/exams/" + examId;
    }

    @PostMapping("/admin/exams/{examId}/submissions/{submissionId}/grade")
    public String gradeSubmission(
            @PathVariable Long examId,
            @PathVariable Long submissionId,
            @RequestParam int marks,
            @RequestParam(required = false) String teacherFeedback) {
        adminService.gradeSubmission(submissionId, marks, teacherFeedback);
        return "redirect:/admin/exams/" + examId + "#grading";
    }

    @GetMapping("/admin/exams/{examId}/results/export")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public org.springframework.http.ResponseEntity<byte[]> exportResultsCsv(@PathVariable Long examId) {
        var rows = leaderboardService.getLeaderboard(examId);
        StringBuilder csv = new StringBuilder("Rank,Student Name,Total Score,Questions Completed,Last Submission\n");
        for (var r : rows) {
            String safeName = r.studentName() != null ? r.studentName().replace("\"", "\"\"") : "";
            csv.append(r.rank()).append(',')
                    .append('"').append(safeName).append('"').append(',')
                    .append(r.totalScore()).append(',')
                    .append(r.problemsSolved()).append(',')
                    .append(r.lastSubmissionAt() != null ? r.lastSubmissionAt() : "")
                    .append('\n');
        }
        byte[] bytes = csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"exam_" + examId + "_results.csv\"")
                .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .body(bytes);
    }

    @PostMapping("/admin/problems/{problemId}/test-cases")
    public String addTestCase(
            @PathVariable Long problemId,
            @RequestParam Long examId,
            @RequestParam String input,
            @RequestParam String expectedOutput,
            @RequestParam(defaultValue = "false") boolean sample) {
        adminService.addTestCase(problemId, input, expectedOutput, sample);
        return "redirect:/admin/exams/" + examId;
    }

    @PostMapping("/admin/exams/{examId}/enroll/csv")
    public String enrollStudentsCsv(
            @PathVariable Long examId,
            @RequestParam("file") MultipartFile file) {
        adminService.enrollStudentsByCsv(examId, file);
        return "redirect:/admin/exams/" + examId;
    }

    @GetMapping("/admin/students/import")
    public String showStudentImport() {
        return "admin/student_import";
    }

    @PostMapping("/admin/students/import")
    public String importStudents(
            @RequestParam("file") MultipartFile file, Model model) {
        try {
            var response = adminService.importStudents(file);
            model.addAttribute("success", true);
            model.addAttribute("message", "Imported: " + response.insertedCount() + ", Skipped Duplicates: " + response.skippedDuplicates() + ", Total Rows: " + response.totalRows());
        } catch (Exception e) {
            model.addAttribute("success", false);
            model.addAttribute("message", "Failed to import students: " + e.getMessage());
        }
        return "admin/student_import";
    }
}
