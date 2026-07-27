package com.clgexam.server.web;

import com.clgexam.common.dto.admin.CreateExamRequest;
import com.clgexam.common.dto.admin.CreateProblemRequest;
import com.clgexam.server.domain.ExamEntity;
import com.clgexam.server.domain.ProblemEntity;
import com.clgexam.server.repository.ExamEnrollmentRepository;
import com.clgexam.server.repository.ExamRepository;
import com.clgexam.server.repository.ExamSessionRepository;
import com.clgexam.server.repository.ProblemRepository;
import com.clgexam.server.repository.StudentRepository;
import com.clgexam.server.repository.TestCaseRepository;
import com.clgexam.server.repository.ViolationRepository;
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
    private final StudentRepository studentRepository;
    private final TestCaseRepository testCaseRepository;
    private final AdminService adminService;
    private final LeaderboardService leaderboardService;

    public AdminWebController(ExamRepository examRepository,
                              ProblemRepository problemRepository,
                              ExamEnrollmentRepository examEnrollmentRepository,
                              ExamSessionRepository examSessionRepository,
                              ViolationRepository violationRepository,
                              StudentRepository studentRepository,
                              TestCaseRepository testCaseRepository,
                              AdminService adminService,
                              LeaderboardService leaderboardService) {
        this.examRepository = examRepository;
        this.problemRepository = problemRepository;
        this.examEnrollmentRepository = examEnrollmentRepository;
        this.examSessionRepository = examSessionRepository;
        this.violationRepository = violationRepository;
        this.studentRepository = studentRepository;
        this.testCaseRepository = testCaseRepository;
        this.adminService = adminService;
        this.leaderboardService = leaderboardService;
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
        
        // Map problems to their test cases
        Map<Long, List<com.clgexam.server.domain.TestCaseEntity>> problemTestCases = new HashMap<>();
        for (ProblemEntity problem : problems) {
            problemTestCases.put(problem.getId(), testCaseRepository.findByProblem_IdOrderByIdAsc(problem.getId()));
        }

        model.addAttribute("exam", exam);
        model.addAttribute("problems", problems);
        model.addAttribute("testCasesMap", problemTestCases);
        model.addAttribute("enrollments", examEnrollmentRepository.findByExam_Id(examId));
        model.addAttribute("sessions", examSessionRepository.findByExam_Id(examId));
        model.addAttribute("violations", violationRepository.findByExamId(examId));
        
        try {
            model.addAttribute("leaderboard", leaderboardService.getLeaderboard(examId));
        } catch (Exception e) {
            model.addAttribute("leaderboard", new ArrayList<>());
        }

        return "admin/exam_detail";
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
            @RequestParam String constraints,
            @RequestParam(required = false) String starterCodeJava,
            @RequestParam(required = false) String starterCodeCpp,
            @RequestParam(required = false) String starterCodePython,
            @RequestParam(defaultValue = "2000") int timeLimitMs,
            @RequestParam(defaultValue = "256") int memoryLimitMb) {
        adminService.createProblem(examId, new CreateProblemRequest(
                title, statement, constraints,
                starterCodeJava, starterCodeCpp, starterCodePython,
                timeLimitMs, memoryLimitMb
        ));
        return "redirect:/admin/exams/" + examId;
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
