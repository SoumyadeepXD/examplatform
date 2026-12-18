package com.clgexam.client.service;

import com.clgexam.common.dto.QrLoginRequest;
import com.clgexam.common.dto.QrLoginResponse;
import com.clgexam.common.dto.StudentLoginRequest;
import com.clgexam.common.dto.SubmissionRequest;
import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.common.dto.BatchSubmissionRequest;
import com.clgexam.common.dto.BatchSubmissionResponse;
import com.clgexam.common.dto.LeaderboardRow;
import com.clgexam.common.dto.ViolationRequest;
import com.clgexam.common.dto.TimeSyncResponse;
import com.clgexam.common.dto.admin.ProblemResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

public class HttpClientService {

    private static final String BASE_URL = resolveBaseUrl();
    private final HttpClient client;
    private final ObjectMapper mapper;

    private static String resolveBaseUrl() {
        String sysProp = System.getProperty("aegis.server.url");
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp.trim().replaceAll("/+$", "");
        }
        for (java.nio.file.Path candidate : List.of(
                java.nio.file.Path.of("aegis-client.properties"),
                java.nio.file.Path.of(System.getProperty("user.home"), ".aegis_shield", "aegis-client.properties")
        )) {
            if (java.nio.file.Files.exists(candidate)) {
                try (var in = java.nio.file.Files.newInputStream(candidate)) {
                    var props = new java.util.Properties();
                    props.load(in);
                    String url = props.getProperty("server.url");
                    if (url != null && !url.isBlank()) {
                        return url.trim().replaceAll("/+$", "");
                    }
                } catch (Exception ignored) {
                }
            }
        }
        try (var in = HttpClientService.class.getResourceAsStream("/client.properties")) {
            if (in != null) {
                var props = new java.util.Properties();
                props.load(in);
                String url = props.getProperty("server.url");
                if (url != null && !url.isBlank()) {
                    return url.trim().replaceAll("/+$", "");
                }
            }
        } catch (Exception ignored) {
        }
        return "http://localhost:8080";
    }

    public static String getBaseUrl() {
        return BASE_URL;
    }

    public static String getWsBaseUrl() {
        if (BASE_URL.startsWith("https://")) {
            return "wss://" + BASE_URL.substring("https://".length());
        }
        if (BASE_URL.startsWith("http://")) {
            return "ws://" + BASE_URL.substring("http://".length());
        }
        return BASE_URL;
    }

    public HttpClientService() {
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.mapper = new ObjectMapper();
    }

    public QrLoginResponse login(String enrollmentNo, String registrationNo, Long examId) throws Exception {
        StudentLoginRequest request = new StudentLoginRequest(enrollmentNo, registrationNo, examId);
        String json = mapper.writeValueAsString(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/student/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            String errorMsg = getErrorMessage(response.body());
            throw new RuntimeException(errorMsg != null ? errorMsg : "Login failed with status " + response.statusCode());
        }

        return mapper.readValue(response.body(), QrLoginResponse.class);
    }

    public QrLoginResponse loginQr(String rawPayload, Long examId) throws Exception {
        QrLoginRequest request = new QrLoginRequest(rawPayload, examId);
        String json = mapper.writeValueAsString(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/student/login/qr"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            String errorMsg = getErrorMessage(response.body());
            throw new RuntimeException(errorMsg != null ? errorMsg : "Login failed with status " + response.statusCode());
        }

        return mapper.readValue(response.body(), QrLoginResponse.class);
    }

    public List<ProblemResponse> fetchProblems(Long examId) throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/student/exams/" + examId + "/problems"))
                .GET()
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            String errorMsg = getErrorMessage(response.body());
            throw new RuntimeException(errorMsg != null ? errorMsg : "Failed to fetch problems");
        }

        return mapper.readValue(response.body(), new TypeReference<List<ProblemResponse>>() {});
    }

    public SubmissionResponse submit(Long studentId, Long problemId, Long examId, String code, boolean autosubmit) throws Exception {
        return submit(studentId, problemId, examId, "java", code, autosubmit);
    }

    public SubmissionResponse submit(Long studentId, Long problemId, Long examId, String language, String code, boolean autosubmit) throws Exception {
        SubmissionRequest request = new SubmissionRequest(studentId, problemId, examId, language, code, autosubmit);
        String json = mapper.writeValueAsString(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/submissions"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(30))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            String errorMsg = getErrorMessage(response.body());
            throw new RuntimeException(errorMsg != null ? errorMsg : "Submission failed");
        }

        return mapper.readValue(response.body(), SubmissionResponse.class);
    }

    public BatchSubmissionResponse submitBatch(BatchSubmissionRequest request) throws Exception {
        String json = mapper.writeValueAsString(request);
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/submissions/batch"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(30))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200 && response.statusCode() != 202) {
            String errorMsg = getErrorMessage(response.body());
            throw new RuntimeException(errorMsg != null ? errorMsg : "Batch submission failed");
        }
        return mapper.readValue(response.body(), BatchSubmissionResponse.class);
    }

    public boolean checkServerStatus() {
        try {
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/api/status"))
                    .GET()
                    .timeout(Duration.ofSeconds(3))
                    .build();
            HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200;
        } catch (Exception e) {
            return false;
        }
    }

    public TimeSyncResponse fetchTimeRemaining(Long examId) throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/exam/" + examId + "/time-remaining"))
                .GET()
                .timeout(Duration.ofSeconds(5))
                .build();
        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Failed to fetch time remaining");
        }
        return mapper.readValue(response.body(), TimeSyncResponse.class);
    }

    public void autosave(Long studentId, Long examId, Long problemId, String code) throws Exception {
        autosave(studentId, examId, problemId, "java", code);
    }

    public void autosave(Long studentId, Long examId, Long problemId, String language, String code) throws Exception {
        SubmissionRequest request = new SubmissionRequest(studentId, problemId, examId, language, code, false);
        String json = mapper.writeValueAsString(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/submissions/autosave"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Autosave failed");
        }
    }

    public String fetchDraft(Long studentId, Long examId, Long problemId) throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/submissions/draft?studentId=" + studentId + "&examId=" + examId + "&problemId=" + problemId))
                .GET()
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 200) {
            var node = mapper.readTree(response.body());
            if (node.has("code")) {
                return node.get("code").asText();
            }
        }
        return "";
    }

    public TimeSyncResponse getTimeRemaining(Long examId) throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/exam/" + examId + "/time-remaining"))
                .GET()
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Failed to fetch time remaining");
        }
        return mapper.readValue(response.body(), TimeSyncResponse.class);
    }

    public List<LeaderboardRow> fetchLeaderboard(Long examId) throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/exam/" + examId + "/leaderboard"))
                .GET()
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Failed to fetch leaderboard");
        }
        return mapper.readValue(response.body(), new TypeReference<List<LeaderboardRow>>() {});
    }

    public void sendHeartbeat(Long sessionId) throws Exception {
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/student/heartbeat?sessionId=" + sessionId))
                .POST(HttpRequest.BodyPublishers.noBody())
                .timeout(Duration.ofSeconds(4))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Heartbeat failed");
        }
    }

    public Long reportViolation(Long sessionId, String type, String detail) throws Exception {
        ViolationRequest request = new ViolationRequest(sessionId, type, detail);
        String json = mapper.writeValueAsString(request);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/violations"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(5))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Failed to report violation");
        }

        try {
            var node = mapper.readTree(response.body());
            if (node.has("violationId")) {
                return node.get("violationId").asLong();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public void uploadViolationFootage(Long violationId, java.io.File file, int durationSeconds) throws Exception {
        String boundary = "---AegisBoundary" + System.currentTimeMillis();
        byte[] fileBytes = java.nio.file.Files.readAllBytes(file.toPath());

        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\n").getBytes());
        out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + file.getName() + "\"\r\n").getBytes());
        out.write("Content-Type: application/octet-stream\r\n\r\n".getBytes());
        out.write(fileBytes);
        out.write("\r\n".getBytes());

        out.write(("--" + boundary + "\r\n").getBytes());
        out.write("Content-Disposition: form-data; name=\"durationSeconds\"\r\n\r\n".getBytes());
        out.write(String.valueOf(durationSeconds).getBytes());
        out.write("\r\n".getBytes());
        out.write(("--" + boundary + "--\r\n").getBytes());

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/api/violations/" + violationId + "/footage"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .timeout(Duration.ofSeconds(20))
                .build();

        HttpResponse<String> response = client.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new RuntimeException("Footage upload failed with status " + response.statusCode() + ": " + response.body());
        }
    }

    private String getErrorMessage(String body) {
        try {
            var node = mapper.readTree(body);
            if (node.has("message")) {
                return node.get("message").asText();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
