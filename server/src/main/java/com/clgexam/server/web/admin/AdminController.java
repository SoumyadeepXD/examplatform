package com.clgexam.server.web.admin;

import com.clgexam.common.dto.admin.AddTestCaseRequest;
import com.clgexam.common.dto.admin.BulkEnrollmentResponse;
import com.clgexam.common.dto.admin.CreateExamRequest;
import com.clgexam.common.dto.admin.CreateProblemRequest;
import com.clgexam.common.dto.admin.EnrollStudentsRequest;
import com.clgexam.common.dto.admin.ExamResponse;
import com.clgexam.common.dto.admin.GradeSubmissionRequest;
import com.clgexam.common.dto.admin.ProblemResponse;
import com.clgexam.common.dto.admin.StudentImportResponse;
import com.clgexam.common.dto.admin.TestCaseResponse;
import com.clgexam.server.service.AdminService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping(path = "/students/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StudentImportResponse> importStudents(@RequestPart("file") MultipartFile file) {
        StudentImportResponse response = adminService.importStudents(file);
        return ResponseEntity.status(201).body(response);
    }

    @PostMapping("/exams")
    public ResponseEntity<ExamResponse> createExam(@Valid @RequestBody CreateExamRequest request) {
        ExamResponse response = adminService.createExam(request);
        return ResponseEntity.created(URI.create("/api/admin/exams/" + response.id())).body(response);
    }

    @PostMapping(path = "/exams/{examId}/enroll", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<BulkEnrollmentResponse> enrollStudentsByIds(
            @PathVariable Long examId,
            @Valid @RequestBody EnrollStudentsRequest request
    ) {
        BulkEnrollmentResponse response = adminService.enrollStudentsByIds(examId, request.studentIds());
        return ResponseEntity.status(201).body(response);
    }

    @PostMapping(path = "/exams/{examId}/enroll", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BulkEnrollmentResponse> enrollStudentsByCsv(
            @PathVariable Long examId,
            @RequestPart("file") MultipartFile file
    ) {
        BulkEnrollmentResponse response = adminService.enrollStudentsByCsv(examId, file);
        return ResponseEntity.status(201).body(response);
    }

    @PostMapping("/exams/{examId}/problems")
    public ResponseEntity<ProblemResponse> createProblem(
            @PathVariable Long examId,
            @Valid @RequestBody CreateProblemRequest request
    ) {
        ProblemResponse response = adminService.createProblem(examId, request);
        return ResponseEntity.created(URI.create("/api/admin/exams/" + examId + "/problems/" + response.id()))
                .body(response);
    }

    @PostMapping("/problems/{problemId}/test-cases")
    public ResponseEntity<TestCaseResponse> addTestCase(
            @PathVariable Long problemId,
            @Valid @RequestBody AddTestCaseRequest request
    ) {
        TestCaseResponse response = adminService.addTestCase(
                problemId,
                request.input(),
                request.expectedOutput(),
                request.sample()
        );
        return ResponseEntity.created(URI.create("/api/admin/problems/" + problemId + "/test-cases/" + response.id()))
                .body(response);
    }

    @PostMapping("/submissions/{submissionId}/grade")
    public ResponseEntity<Void> gradeSubmission(
            @PathVariable Long submissionId,
            @Valid @RequestBody GradeSubmissionRequest request
    ) {
        adminService.gradeSubmission(submissionId, request.marks(), request.teacherFeedback());
        return ResponseEntity.ok().build();
    }
}
