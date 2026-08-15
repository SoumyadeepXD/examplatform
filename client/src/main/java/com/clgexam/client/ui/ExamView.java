package com.clgexam.client.ui;

import com.clgexam.client.service.HttpClientService;
import com.clgexam.client.service.StompClient;
import com.clgexam.common.dto.QrLoginResponse;
import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.common.dto.TimeSyncResponse;
import com.clgexam.common.dto.admin.ProblemResponse;
import com.clgexam.common.model.Verdict;
import com.clgexam.client.util.WindowsLockdownHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.web.WebView;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;
import java.io.InputStream;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ExamView extends StackPane {

    private final QrLoginResponse session;
    private final HttpClientService httpClientService;

    private final ListView<ProblemResponse> problemListView;
    private final WebView descriptionWebView;
    private final WebView editorWebView;

    private final Button submitButton;
    private final Label statusLabel;
    private final VBox verdictContainer;

    private final Map<Long, String> problemDrafts = new HashMap<>();
    private ProblemResponse currentProblem = null;
    private boolean editorLoaded = false;

    private Label timerLabel;
    private long remainingSeconds = 0;
    private Timeline clientTickTimeline;
    private Timeline autosaveTimeline;
    private StompClient stompClient;
    private boolean isSubmitted = false;

    private BorderPane mainLayout;
    private VBox blockOverlay;
    private boolean devMode = true;
    private boolean shutdownEnabled = false;
    private List<String> blacklist = List.of("obs", "obs64", "teamviewer", "anydesk", "vboxservice", "vmware", "zoom",
            "discord");
    private long firstExtraMonitorDetectedAt = 0;

    private Timeline monitorCheckTimeline;
    private ScheduledExecutorService processScannerExecutor;
    private Timeline heartbeatTimeline;

    private com.clgexam.client.service.WebcamService webcamService;
    private com.clgexam.client.service.AnomalyDetectorService anomalyDetectorService;

    public ExamView(QrLoginResponse session, HttpClientService httpClientService) {
        this(session, httpClientService, null);
    }

    public ExamView(QrLoginResponse session, HttpClientService httpClientService, com.clgexam.client.service.WebcamService webcamService) {
        this.session = session;
        this.httpClientService = httpClientService;
        this.webcamService = webcamService;
        this.anomalyDetectorService = new com.clgexam.client.service.AnomalyDetectorService(httpClientService, session.sessionId());

        if (this.webcamService != null) {
            this.webcamService.setFrameCallback(null);
            this.webcamService.setQrCallback(null);
            this.webcamService.setRawFrameCallback(anomalyDetectorService::processFrame);
            if (!this.webcamService.isRunning()) {
                this.webcamService.start();
            }
        } else {
            this.webcamService = new com.clgexam.client.service.WebcamService(null, null);
            this.webcamService.setRawFrameCallback(anomalyDetectorService::processFrame);
            new Thread(() -> this.webcamService.start(), "webcam-anomaly-init").start();
        }

        loadConfig();

        this.setStyle("-fx-background-color: #121212;");
        this.mainLayout = new BorderPane();
        mainLayout.setStyle("-fx-background-color: #121212;");

        // Top Navigation Bar
        HBox topBar = new HBox();
        topBar.setPadding(new Insets(15, 20, 15, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color: #1e1e1e; -fx-border-color: #2d2d2d; -fx-border-width: 0 0 1 0;");

        Label examTitleLabel = new Label("Exam Session - Exam ID: " + session.examId());
        examTitleLabel.setFont(Font.font("System", FontWeight.BOLD, 16));
        examTitleLabel.setTextFill(Color.web("#e0e0e0"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label studentInfoLabel = new Label("Student ID: " + session.studentId());
        studentInfoLabel.setFont(Font.font("System", FontWeight.NORMAL, 14));
        studentInfoLabel.setTextFill(Color.web("#aaaaaa"));

        timerLabel = new Label("Time Remaining: --:--:--");
        timerLabel.setFont(Font.font("System", FontWeight.BOLD, 14));
        timerLabel.setTextFill(Color.web("#03dac6"));

        Button leaderboardBtn = new Button("Leaderboard");
        leaderboardBtn.setFont(Font.font("System", FontWeight.BOLD, 13));
        leaderboardBtn.setStyle(
                "-fx-background-color: #6200ee; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
        leaderboardBtn.setOnAction(e -> openLeaderboard());
        leaderboardBtn.setOnMouseEntered(ev -> {
            if (!leaderboardBtn.isDisable()) {
                leaderboardBtn.setStyle(
                        "-fx-background-color: #7c4dff; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
            }
        });
        leaderboardBtn.setOnMouseExited(ev -> {
            if (!leaderboardBtn.isDisable()) {
                leaderboardBtn.setStyle(
                        "-fx-background-color: #6200ee; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
            }
        });

        topBar.getChildren().addAll(
                examTitleLabel,
                spacer,
                timerLabel,
                new Region() {
                    {
                        setPrefWidth(20);
                    }
                },
                leaderboardBtn,
                new Region() {
                    {
                        setPrefWidth(20);
                    }
                },
                studentInfoLabel);
        mainLayout.setTop(topBar);

        // Left Pane: Problem List + Description
        VBox leftPane = new VBox();
        leftPane.setPadding(new Insets(10));
        leftPane.setSpacing(10);
        VBox.setVgrow(leftPane, Priority.ALWAYS);

        Label problemsTitle = new Label("PROBLEMS");
        problemsTitle.setFont(Font.font("System", FontWeight.BOLD, 11));
        problemsTitle.setTextFill(Color.web("#888888"));

        problemListView = new ListView<>();
        problemListView.setPrefHeight(150);
        problemListView.setStyle(
                "-fx-background-color: #1e1e1e; " +
                        "-fx-control-inner-background: #1e1e1e; " +
                        "-fx-background-insets: 0; " +
                        "-fx-border-color: #2d2d2d; " +
                        "-fx-border-radius: 4;");
        problemListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(ProblemResponse problem, boolean empty) {
                super.updateItem(problem, empty);
                if (empty || problem == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(problem.title());
                    setTextFill(Color.web("#e0e0e0"));
                    setFont(Font.font("System", FontWeight.BOLD, 13));
                    setStyle("-fx-background-color: #1e1e1e; -fx-padding: 8 12;");
                }
            }
        });

        problemListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                switchProblem(newVal);
            }
        });

        Label statementTitle = new Label("PROBLEM STATEMENT");
        statementTitle.setFont(Font.font("System", FontWeight.BOLD, 11));
        statementTitle.setTextFill(Color.web("#888888"));

        descriptionWebView = new WebView();
        descriptionWebView.setStyle("-fx-background-color: #1e1e1e;");
        VBox.setVgrow(descriptionWebView, Priority.ALWAYS);

        leftPane.getChildren().addAll(problemsTitle, problemListView, statementTitle, descriptionWebView);

        // Right Pane: Editor + Control panel
        VBox rightPane = new VBox();
        rightPane.setPadding(new Insets(10));
        rightPane.setSpacing(10);
        VBox.setVgrow(rightPane, Priority.ALWAYS);

        Label editorTitle = new Label("CODE EDITOR (JAVA)");
        editorTitle.setFont(Font.font("System", FontWeight.BOLD, 11));
        editorTitle.setTextFill(Color.web("#888888"));

        editorWebView = new WebView();
        editorWebView.setMinHeight(300);
        VBox.setVgrow(editorWebView, Priority.ALWAYS);

        editorWebView.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == javafx.concurrent.Worker.State.SUCCEEDED) {
                editorLoaded = true;
                if (currentProblem != null) {
                    loadCodeToEditor(getCodeForProblem(currentProblem));
                }
            }
        });

        URL editorUrl = getClass().getResource("/editor/editor.html");
        if (editorUrl != null) {
            editorWebView.getEngine().load(editorUrl.toExternalForm());
        }

        // Submissions & Verdicts section
        VBox submissionPanel = new VBox(10);
        submissionPanel.setPadding(new Insets(15));
        submissionPanel.setStyle(
                "-fx-background-color: #1e1e1e; -fx-border-color: #2d2d2d; -fx-border-radius: 4; -fx-background-radius: 4;");

        HBox controlBox = new HBox(15);
        controlBox.setAlignment(Pos.CENTER_LEFT);

        submitButton = new Button("Submit Code");
        submitButton.setFont(Font.font("System", FontWeight.BOLD, 14));
        submitButton.setMinWidth(130);
        submitButton.setMinHeight(36);
        submitButton.setStyle(
                "-fx-background-color: #6200ee; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
        submitButton.setOnAction(e -> handleSubmit());

        submitButton.setOnMouseEntered(e -> {
            if (!submitButton.isDisable()) {
                submitButton.setStyle(
                        "-fx-background-color: #7c4dff; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
            }
        });
        submitButton.setOnMouseExited(e -> {
            if (!submitButton.isDisable()) {
                submitButton.setStyle(
                        "-fx-background-color: #6200ee; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
            }
        });

        statusLabel = new Label("Select a problem to begin.");
        statusLabel.setFont(Font.font("System", FontWeight.NORMAL, 13));
        statusLabel.setTextFill(Color.web("#888888"));

        controlBox.getChildren().addAll(submitButton, statusLabel);

        verdictContainer = new VBox(5);
        verdictContainer.setVisible(false);
        verdictContainer.setManaged(false);

        submissionPanel.getChildren().addAll(controlBox, verdictContainer);
        rightPane.getChildren().addAll(editorTitle, editorWebView, submissionPanel);

        // Split Pane
        SplitPane splitPane = new SplitPane();
        splitPane.setOrientation(Orientation.HORIZONTAL);
        splitPane.getItems().addAll(leftPane, rightPane);
        splitPane.setDividerPositions(0.4);
        splitPane.setStyle("-fx-background-color: #121212; -fx-box-border: transparent;");

        mainLayout.setCenter(splitPane);

        // Build blockOverlay warning pane
        blockOverlay = new VBox(20);
        blockOverlay.setStyle("-fx-background-color: rgba(18, 18, 18, 0.95);");
        blockOverlay.setAlignment(Pos.CENTER);
        Label blockLabel = new Label("Please disconnect additional monitors before continuing.");
        blockLabel.setFont(Font.font("System", FontWeight.BOLD, 22));
        blockLabel.setTextFill(Color.web("#cf6679"));
        blockOverlay.getChildren().add(blockLabel);
        blockOverlay.setVisible(false);
        blockOverlay.setManaged(false);

        // Add mainLayout and blockOverlay to StackPane (this)
        this.getChildren().addAll(mainLayout, blockOverlay);

        // Scene assignment listener
        this.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                setupSceneFilters(newScene);
                // Listen to window focus loss (soft violation)
                newScene.windowProperty().addListener((obsW, oldW, newW) -> {
                    if (newW != null) {
                        newW.focusedProperty().addListener((obsF, oldF, isFocused) -> {
                            if (!devMode && !isFocused && !isSubmitted) {
                                fireViolation("FOCUS_LOST", "Application window lost focus.");
                            }
                        });
                    }
                });
                if (!devMode) {
                    Stage stage = (Stage) newScene.getWindow();
                    javafx.geometry.Rectangle2D screenBounds =
                            Screen.getPrimary().getBounds();
                    stage.setX(screenBounds.getMinX());
                    stage.setY(screenBounds.getMinY());
                    stage.setWidth(screenBounds.getWidth());
                    stage.setHeight(screenBounds.getHeight());

                    stage.setAlwaysOnTop(true);
                    stage.setResizable(false);

                    stage.setOnCloseRequest(event -> {
                        event.consume();
                        fireViolation("CLOSE_ATTEMPT", "Attempted to close the application window.");
                    });
                }
            }
        });

        // Disable WebView context menu
        editorWebView.setContextMenuEnabled(false);

        // Scanners & hooks initialization
        if (!devMode) {
            WindowsLockdownHelper.installHook();
            startMonitorCheck();
            startProcessScanner();
        }
        startHeartbeat();

        loadProblems();
        setupWebSocket();
        setupClientTick();
        setupAutosave();
    }

    private void loadProblems() {
        new Thread(() -> {
            try {
                List<ProblemResponse> problems = httpClientService.fetchProblems(session.examId());
                Platform.runLater(() -> {
                    problemListView.setItems(FXCollections.observableArrayList(problems));
                    if (!problems.isEmpty()) {
                        problemListView.getSelectionModel().select(0);
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    statusLabel.setText("Error loading problems: " + ex.getMessage());
                    statusLabel.setTextFill(Color.web("#cf6679"));
                });
            }
        }).start();
    }

    private void switchProblem(ProblemResponse problem) {
        if (currentProblem != null && editorLoaded) {
            String currentCode = getCodeFromEditor();
            problemDrafts.put(currentProblem.id(), currentCode);
        }

        currentProblem = problem;

        String statementHtml = String.format(
                "<html>" +
                        "<head>" +
                        "<style>" +
                        "  body { background-color: #1e1e1e; color: #d4d4d4; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; padding: 15px; line-height: 1.6; font-size: 14px; }"
                        +
                        "  h2 { color: #ffffff; margin-top: 0; }" +
                        "  pre { background-color: #2d2d2d; padding: 10px; border-radius: 4px; border: 1px solid #3d3d3d; font-family: monospace; overflow-x: auto; color: #9cdcfe; }"
                        +
                        "  .section-title { font-weight: bold; color: #03dac6; margin-top: 15px; margin-bottom: 5px; }"
                        +
                        "  .meta { color: #888888; font-size: 12px; margin-bottom: 15px; }" +
                        "  .statement { white-space: pre-wrap; }" +
                        "</style>" +
                        "</head>" +
                        "<body>" +
                        "  <h2>%s</h2>" +
                        "  <div class='meta'>Time Limit: %d ms | Memory Limit: %d MB</div>" +
                        "  <div class='statement'>%s</div>" +
                        "  <div class='section-title'>Constraints:</div>" +
                        "  <pre>%s</pre>" +
                        "</body>" +
                        "</html>",
                problem.title(),
                problem.timeLimitMs(),
                problem.memoryLimitMb(),
                problem.statement(),
                problem.constraints() != null ? problem.constraints() : "None");
        descriptionWebView.getEngine().loadContent(statementHtml);

        if (!problemDrafts.containsKey(problem.id())) {
            statusLabel.setText("Checking for saved draft...");
            new Thread(() -> {
                try {
                    String draft = httpClientService.fetchDraft(session.studentId(), session.examId(), problem.id());
                    Platform.runLater(() -> {
                        if (draft != null && !draft.trim().isEmpty()) {
                            problemDrafts.put(problem.id(), draft);
                        }
                        if (currentProblem != null && currentProblem.id().equals(problem.id())) {
                            if (editorLoaded) {
                                loadCodeToEditor(getCodeForProblem(problem));
                            }
                            statusLabel.setText("Coding: " + problem.title());
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        if (currentProblem != null && currentProblem.id().equals(problem.id())) {
                            if (editorLoaded) {
                                loadCodeToEditor(getCodeForProblem(problem));
                            }
                            statusLabel.setText("Coding: " + problem.title() + " (Failed to load draft)");
                        }
                    });
                }
            }).start();
        } else {
            if (editorLoaded) {
                loadCodeToEditor(getCodeForProblem(problem));
            }
            statusLabel.setText("Coding: " + problem.title());
        }

        statusLabel.setTextFill(Color.web("#aaaaaa"));
        hideVerdict();
    }

    private String getCodeForProblem(ProblemResponse problem) {
        if (problemDrafts.containsKey(problem.id())) {
            return problemDrafts.get(problem.id());
        }
        return problem.starterCodeJava() != null
                ? problem.starterCodeJava()
                : "public class Main {\n    public static void main(String[] args) {\n        // Write your code here\n    }\n}";
    }

    private String getCodeFromEditor() {
        if (!editorLoaded)
            return "";
        try {
            Object result = editorWebView.getEngine().executeScript("getCode()");
            return result != null ? result.toString() : "";
        } catch (Exception ex) {
            return "";
        }
    }

    private void loadCodeToEditor(String code) {
        if (!editorLoaded)
            return;
        try {
            String escapedCode = code
                    .replace("\\", "\\\\")
                    .replace("`", "\\`")
                    .replace("$", "\\$");
            editorWebView.getEngine().executeScript(String.format("setCode(`%s`)", escapedCode));
        } catch (Exception ex) {
            // Ignore
        }
    }

    private void handleSubmit() {
        if (currentProblem == null)
            return;

        String code = getCodeFromEditor();
        if (code.trim().isEmpty()) {
            statusLabel.setText("Cannot submit empty code.");
            statusLabel.setTextFill(Color.web("#cf6679"));
            return;
        }

        submitButton.setDisable(true);
        submitButton.setText("Submitting...");
        statusLabel.setText("Judging submission on server...");
        statusLabel.setTextFill(Color.web("#aaaaaa"));
        hideVerdict();

        new Thread(() -> {
            try {
                if (anomalyDetectorService != null) {
                    anomalyDetectorService.uploadAllPendingClips();
                }
                SubmissionResponse response = httpClientService.submit(
                        session.studentId(),
                        currentProblem.id(),
                        session.examId(),
                        code,
                        false);
                Platform.runLater(() -> {
                    if (response.verdict() == Verdict.PENDING) {
                        statusLabel.setText("Submission received, judging in progress...");
                        statusLabel.setTextFill(Color.web("#aaaaaa"));
                        submitButton.setDisable(true);
                        submitButton.setText("Judging...");
                    } else {
                        displayVerdict(response);
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    statusLabel.setText("Submission error: " + ex.getMessage());
                    statusLabel.setTextFill(Color.web("#cf6679"));
                    submitButton.setDisable(false);
                    submitButton.setText("Submit Code");
                });
            }
        }).start();
    }

    private void displayVerdict(SubmissionResponse response) {
        submitButton.setDisable(false);
        submitButton.setText("Submit Code");

        verdictContainer.getChildren().clear();

        Label verdictLabel = new Label("VERDICT: " + response.verdict() + " (Score: " + response.score() + ")");
        verdictLabel.setFont(Font.font("System", FontWeight.BOLD, 15));

        Color color;
        switch (response.verdict()) {
            case AC:
                color = Color.web("#03dac6");
                statusLabel.setText("All test cases passed!");
                statusLabel.setTextFill(color);
                break;
            case TLE:
            case MLE:
                color = Color.web("#ffb74d");
                statusLabel.setText("Limit exceeded: " + response.diagnostic());
                statusLabel.setTextFill(color);
                break;
            case CE:
                color = Color.web("#e57373");
                statusLabel.setText("Compilation failed.");
                statusLabel.setTextFill(color);
                break;
            default:
                color = Color.web("#cf6679");
                statusLabel.setText(response.diagnostic());
                statusLabel.setTextFill(color);
                break;
        }
        verdictLabel.setTextFill(color);
        verdictContainer.getChildren().add(verdictLabel);

        if (response.diagnostic() != null && !response.diagnostic().isEmpty() && response.verdict() == Verdict.CE) {
            TextArea diagArea = new TextArea(response.diagnostic());
            diagArea.setEditable(false);
            diagArea.setPrefRowCount(4);
            diagArea.setStyle(
                    "-fx-control-inner-background: #2d2d2d; " +
                            "-fx-text-fill: #e57373; " +
                            "-fx-font-family: monospace; " +
                            "-fx-font-size: 12px; " +
                            "-fx-background-color: #2d2d2d;");
            verdictContainer.getChildren().add(diagArea);
        }

        if (response.testCases() != null && !response.testCases().isEmpty()) {
            Label casesTitle = new Label("Test Cases:");
            casesTitle.setFont(Font.font("System", FontWeight.BOLD, 12));
            casesTitle.setTextFill(Color.web("#888888"));
            verdictContainer.getChildren().add(casesTitle);

            HBox casesBox = new HBox(10);
            casesBox.setPadding(new Insets(5, 0, 5, 0));
            for (SubmissionResponse.TestCaseResult tc : response.testCases()) {
                Label tcLabel = new Label("Case " + tc.caseIndex() + ": " + tc.verdict());
                tcLabel.setPadding(new Insets(4, 8, 4, 8));
                String tcBg = tc.passed() ? "#1b5e20" : "#b71c1c";
                String tcText = "#ffffff";
                tcLabel.setStyle(String.format(
                        "-fx-background-color: %s; -fx-text-fill: %s; -fx-background-radius: 3; -fx-font-size: 11px;",
                        tcBg, tcText));
                casesBox.getChildren().add(tcLabel);
            }
            verdictContainer.getChildren().add(casesBox);
        }

        verdictContainer.setVisible(true);
        verdictContainer.setManaged(true);
    }

    private void hideVerdict() {
        verdictContainer.setVisible(false);
        verdictContainer.setManaged(false);
    }

    private void setupWebSocket() {
        String wsUrl = "ws://localhost:8080/ws/exam/" + session.examId();
        String timeTopic = "/topic/exam/" + session.examId() + "/time";
        String studentTopic = "/topic/exam/" + session.examId() + "/student/" + session.studentId();
        ObjectMapper mapper = new ObjectMapper();

        stompClient = new StompClient(
                wsUrl,
                timeTopic,
                studentTopic,
                payload -> {
                    try {
                        var node = mapper.readTree(payload);
                        if (node.has("type")) {
                            String type = node.get("type").asText();
                            if ("TIME_SYNC".equals(type)) {
                                long secs = node.get("remainingSeconds").asLong();
                                Platform.runLater(() -> syncTimer(secs));
                            } else if ("FORCE_SUBMIT".equals(type)) {
                                Platform.runLater(this::triggerForcedSubmit);
                            } else if ("FORCE_SUBMIT_AND_SHUTDOWN".equals(type)) {
                                String detail = node.has("detail") ? node.get("detail").asText() : "Policy violation";
                                Platform.runLater(() -> triggerForcedSubmitAndShutdown(detail));
                            } else if ("JUDGE_RESULT".equals(type)) {
                                try {
                                    var responseNode = node.get("response");
                                    SubmissionResponse response = mapper.treeToValue(responseNode, SubmissionResponse.class);
                                    Platform.runLater(() -> displayVerdict(response));
                                } catch (Exception e) {
                                    System.err.println("Failed to parse JUDGE_RESULT payload: " + e.getMessage());
                                }
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("Failed to parse websocket payload: " + e.getMessage());
                    }
                },
                () -> System.out.println("WebSocket sync connected."),
                () -> System.out.println("WebSocket disconnected."));
        stompClient.connect();
    }

    private void syncTimer(long seconds) {
        this.remainingSeconds = seconds;
        updateTimerLabel();
        if (seconds <= 0) {
            triggerForcedSubmit();
        }
    }

    private void setupClientTick() {
        clientTickTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (remainingSeconds > 0) {
                remainingSeconds--;
                updateTimerLabel();
                if (remainingSeconds == 0) {
                    triggerForcedSubmit();
                }
            }
        }));
        clientTickTimeline.setCycleCount(Timeline.INDEFINITE);
        clientTickTimeline.play();
    }

    private void updateTimerLabel() {
        long h = remainingSeconds / 3600;
        long m = (remainingSeconds % 3600) / 60;
        long s = remainingSeconds % 60;
        String timeStr = String.format("%02d:%02d:%02d", h, m, s);
        timerLabel.setText("Time Remaining: " + timeStr);

        if (remainingSeconds <= 10) {
            timerLabel.setTextFill(Color.web("#cf6679"));
            timerLabel.setOpacity(timerLabel.getOpacity() == 1.0 ? 0.4 : 1.0);
        } else {
            timerLabel.setTextFill(Color.web("#03dac6"));
            timerLabel.setOpacity(1.0);
        }
    }

    private void setupAutosave() {
        autosaveTimeline = new Timeline(new KeyFrame(Duration.seconds(25), e -> {
            if (currentProblem != null && editorLoaded && remainingSeconds > 0) {
                String code = getCodeFromEditor();
                if (!code.trim().isEmpty()) {
                    new Thread(() -> {
                        try {
                            httpClientService.autosave(
                                    session.studentId(),
                                    session.examId(),
                                    currentProblem.id(),
                                    code);
                            System.out.println("Autosave successful for problem: " + currentProblem.title());
                        } catch (Exception ex) {
                            System.err.println("Autosave failed: " + ex.getMessage());
                        }
                    }).start();
                }
            }
        }));
        autosaveTimeline.setCycleCount(Timeline.INDEFINITE);
        autosaveTimeline.play();
    }

    private void triggerForcedSubmit() {
        if (isSubmitted)
            return;
        isSubmitted = true;

        if (clientTickTimeline != null)
            clientTickTimeline.stop();
        if (autosaveTimeline != null)
            autosaveTimeline.stop();
        if (stompClient != null)
            stompClient.disconnect();

        submitButton.setDisable(true);
        statusLabel.setText("Time's up — your code has been submitted automatically.");
        statusLabel.setTextFill(Color.web("#cf6679"));

        if (editorLoaded) {
            try {
                editorWebView.getEngine().executeScript(
                        "document.getElementById('editor').readOnly = true; document.getElementById('editor').disabled = true;");
            } catch (Exception e) {
                // Ignore
            }
        }

        if (currentProblem != null && editorLoaded) {
            String code = getCodeFromEditor();
            new Thread(() -> {
                try {
                    if (anomalyDetectorService != null) {
                        anomalyDetectorService.uploadAllPendingClips();
                    }
                    SubmissionResponse response = httpClientService.submit(
                            session.studentId(),
                            currentProblem.id(),
                            session.examId(),
                            code,
                            true);
                    Platform.runLater(() -> {
                        displayVerdict(response);
                        submitButton.setDisable(true);
                        Alert alert = new Alert(Alert.AlertType.WARNING);
                        alert.setTitle("Exam Ended");
                        alert.setHeaderText("Exam Time's Up!");
                        alert.setContentText("Time has run out. Your code has been automatically submitted.");
                        alert.showAndWait();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        statusLabel.setText("Auto-submit final save failed: " + ex.getMessage());
                        statusLabel.setTextFill(Color.web("#cf6679"));
                    });
                }
            }).start();
        }
    }

    private void openLeaderboard() {
        if (this.getScene() != null) {
            LeaderboardView lbView = new LeaderboardView(session, httpClientService, () -> {
                this.getScene().setRoot(this);
            });
            this.getScene().setRoot(lbView);
        }
    }

    public void cleanup() {
        if (!devMode) {
            WindowsLockdownHelper.uninstallHook();
        }
        if (anomalyDetectorService != null) {
            new Thread(() -> anomalyDetectorService.uploadAllPendingClips(), "anomaly-cleanup-upload").start();
        }
        if (webcamService != null) {
            webcamService.stop();
        }
        if (stompClient != null) {
            stompClient.disconnect();
        }
        if (clientTickTimeline != null) {
            clientTickTimeline.stop();
        }
        if (autosaveTimeline != null) {
            autosaveTimeline.stop();
        }
        if (monitorCheckTimeline != null) {
            monitorCheckTimeline.stop();
        }
        if (heartbeatTimeline != null) {
            heartbeatTimeline.stop();
        }
        if (processScannerExecutor != null) {
            processScannerExecutor.shutdownNow();
        }
    }

    private void loadConfig() {
        Properties props = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/client.properties")) {
            if (in != null) {
                props.load(in);
                this.devMode = Boolean.parseBoolean(props.getProperty("devMode", "true"));
                this.shutdownEnabled = Boolean.parseBoolean(props.getProperty("lockdown.shutdown-enabled", "false"));
                String bl = props.getProperty("blacklist");
                if (bl != null && !bl.trim().isEmpty()) {
                    this.blacklist = List.of(bl.split(","));
                }
            }
        } catch (Exception e) {
            // Use defaults
        }
        System.out.println("Client Lockdown Config - devMode: " + devMode + ", shutdownEnabled: " + shutdownEnabled
                + ", blacklist: " + blacklist);
    }

    private void setupSceneFilters(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            boolean isMacMeta = System.getProperty("os.name").toLowerCase().contains("mac") && event.isMetaDown();
            String code = event.getCode().toString();

            // Block Escape key if in full screen
            if (!devMode && event.getCode() == KeyCode.ESCAPE) {
                event.consume();
            }

            // Developer escape key combo: Ctrl+Shift+Alt+Q
            if (event.isControlDown() && event.isShiftDown() && event.isAltDown() && event.getCode() == KeyCode.Q) {
                System.out.println("Developer backdoor escape triggered.");
                cleanup();
                Platform.exit();
                System.exit(0);
            }

            // Block copy/paste shortcuts inside the editor (log CLIPBOARD_PASTE violation)
            // Paste (Cmd+V / Ctrl+V)
            // Block copy/paste shortcuts inside the editor (log CLIPBOARD_PASTE violation)
            // Paste (Cmd+V / Ctrl+V) — only enforced outside devMode.
            if (!devMode && (isMacMeta || event.isControlDown()) && "V".equals(code)) {
                event.consume();
                fireViolation("CLIPBOARD_PASTE", "Attempted clipboard paste shortcut");
                statusLabel.setText("Paste action is locked during exam.");
                statusLabel.setTextFill(Color.web("#cf6679"));
            }

            // Consume system shortcuts on macOS — only enforced outside devMode.
            if (!devMode && isMacMeta && ("M".equals(code) || "H".equals(code) || "Q".equals(code))) {
                event.consume();
                fireViolation("SHORTCUT_ATTEMPT", "Attempted system shortcut: Cmd+" + code);
            }
        });
    }

    private void startMonitorCheck() {
        monitorCheckTimeline = new Timeline(new KeyFrame(Duration.seconds(10), e -> {
            int monitorCount = Screen.getScreens().size();
            if (monitorCount > 1) {
                blockOverlay.setVisible(true);
                blockOverlay.setManaged(true);
                if (firstExtraMonitorDetectedAt == 0) {
                    firstExtraMonitorDetectedAt = System.currentTimeMillis();
                }
                long duration = System.currentTimeMillis() - firstExtraMonitorDetectedAt;
                if (duration > 30000) {
                    fireViolation("EXTRA_MONITOR", "Multiple displays detected for " + (duration / 1000) + " seconds.");
                } else {
                    fireViolation("EXTRA_MONITOR_WARN", "Multiple displays detected: grace period active.");
                }
            } else {
                blockOverlay.setVisible(false);
                blockOverlay.setManaged(false);
                firstExtraMonitorDetectedAt = 0;
            }
        }));
        monitorCheckTimeline.setCycleCount(Timeline.INDEFINITE);
        monitorCheckTimeline.play();
    }

    private void startProcessScanner() {
        processScannerExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread t = new Thread(runnable, "ProcessScannerThread");
            t.setDaemon(true);
            return t;
        });
        processScannerExecutor.scheduleAtFixedRate(this::scanProcesses, 0, 30, TimeUnit.SECONDS);
    }

    private void scanProcesses() {
        try {
            ProcessHandle.allProcesses().forEach(ph -> {
                ph.info().command().ifPresent(cmd -> {
                    String cmdLower = cmd.toLowerCase();
                    for (String blacklisted : blacklist) {
                        if (cmdLower.contains("/" + blacklisted.toLowerCase())
                                || cmdLower.endsWith(blacklisted.toLowerCase())) {
                            fireViolation("BLACKLISTED_PROCESS", "Detected running blacklisted process: " + cmd);
                        }
                    }
                });
            });
        } catch (Exception ex) {
            System.err.println("Error scanning running processes: " + ex.getMessage());
        }
    }

    private void startHeartbeat() {
        heartbeatTimeline = new Timeline(new KeyFrame(Duration.seconds(5), e -> {
            new Thread(() -> {
                try {
                    httpClientService.sendHeartbeat(session.sessionId());
                } catch (Exception ex) {
                    System.err.println("Heartbeat dispatch failed: " + ex.getMessage());
                }
            }).start();
        }));
        heartbeatTimeline.setCycleCount(Timeline.INDEFINITE);
        heartbeatTimeline.play();
    }

    private void fireViolation(String type, String detail) {
        new Thread(() -> {
            try {
                httpClientService.reportViolation(session.sessionId(), type, detail);
                System.out.println("Reported violation: " + type + " (" + detail + ")");
            } catch (Exception ex) {
                System.err.println("Failed to report violation: " + ex.getMessage());
            }
        }).start();
    }

    private void triggerForcedSubmitAndShutdown(String detail) {
        if (isSubmitted)
            return;
        isSubmitted = true;

        cleanup();

        submitButton.setDisable(true);
        statusLabel.setText("Policy violation detected: " + detail + ". Initiating shutdown...");
        statusLabel.setTextFill(Color.web("#cf6679"));

        if (editorLoaded) {
            try {
                editorWebView.getEngine().executeScript(
                        "document.getElementById('editor').readOnly = true; " +
                                "document.getElementById('editor').disabled = true;");
            } catch (Exception e) {
                // Ignore
            }
        }

        new Thread(() -> {
            if (anomalyDetectorService != null) {
                anomalyDetectorService.uploadAllPendingClips();
            }
            if (currentProblem != null && editorLoaded) {
                String code = getCodeFromEditor();
                try {
                    httpClientService.submit(
                            session.studentId(),
                            currentProblem.id(),
                            session.examId(),
                            code,
                            true);
                    System.out.println("Violation auto-submit successfully uploaded.");
                } catch (Exception ex) {
                    System.err.println("Violation auto-submit upload failed: " + ex.getMessage());
                }
            }

            try {
                Thread.sleep(2500);
            } catch (InterruptedException e) {
                // Ignore
            }

            Platform.runLater(this::executeSystemShutdown);
        }).start();
    }

    private void executeSystemShutdown() {
        if (!shutdownEnabled) {
            System.out.println(
                    "[SHUTDOWN BYPASS] lockdown.shutdown-enabled is false. System shutdown would trigger now.");
            statusLabel.setText("Shutdown bypassed (dev mode).");
            return;
        }

        String os = System.getProperty("os.name").toLowerCase();
        try {
            if (os.contains("win")) {
                Runtime.getRuntime().exec(new String[] { "shutdown", "/s", "/t", "0" });
            } else if (os.contains("mac")) {
                System.out.println("macOS shutdown command executing...");
                Runtime.getRuntime()
                        .exec(new String[] { "osascript", "-e", "tell app \"System Events\" to shut down" });
            } else { // Linux
                Runtime.getRuntime().exec(new String[] { "systemctl", "poweroff" });
            }
        } catch (Exception e) {
            System.err.println("Failed to execute system shutdown command: " + e.getMessage());
        }
    }
}
