package com.clgexam.client.ui;

import com.clgexam.client.service.HttpClientService;
import com.clgexam.client.service.StompClient;
import com.clgexam.common.dto.BatchSubmissionRequest;
import com.clgexam.common.dto.BatchSubmissionResponse;
import com.clgexam.common.dto.QrLoginResponse;
import com.clgexam.common.dto.SubmissionResponse;
import com.clgexam.common.dto.TimeSyncResponse;
import com.clgexam.common.dto.admin.ProblemResponse;
import com.clgexam.common.model.QuestionType;
import com.clgexam.common.model.Verdict;
import com.clgexam.client.util.SystemCheckUtil;
import com.clgexam.client.util.WindowsLockdownHelper;
import com.fasterxml.jackson.core.type.TypeReference;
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
    private final Label editorTitle;
    private final StackPane workspaceStack;
    private final VBox writtenContainer;
    private final TextArea writtenAnswerArea;
    private final Label wordCountLabel;
    private final VBox mcqContainer;
    private final VBox mcqOptionsBox;
    private final ToggleGroup mcqToggleGroup;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final Button saveLocalButton;
    private final Button submitButton;
    private final Label statusLabel;
    private final VBox verdictContainer;
    private Label blockLabel;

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

        this.setStyle("-fx-background-color: " + Theme.bgPrimaryHex() + ";");
        this.mainLayout = new BorderPane();
        mainLayout.setStyle("-fx-background-color: " + Theme.bgPrimaryHex() + ";");

        HBox topBar = new HBox();
        topBar.setPadding(new Insets(12, 20, 12, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color: " + Theme.bgSecondaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-width: 0 0 1 0;");

        Label examTitleLabel = new Label("Exam Session - Exam ID: " + session.examId());
        examTitleLabel.setFont(Theme.font(14, FontWeight.BOLD));
        examTitleLabel.setTextFill(Theme.textPrimary());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label studentInfoLabel = new Label("Student ID: " + session.studentId());
        studentInfoLabel.setFont(Theme.font(12, FontWeight.NORMAL));
        studentInfoLabel.setTextFill(Theme.textSecondary());

        timerLabel = new Label("Time Remaining: --:--:--");
        timerLabel.setFont(Theme.font(13, FontWeight.BOLD));
        timerLabel.setTextFill(Theme.accent());

        topBar.getChildren().addAll(
                examTitleLabel,
                spacer,
                timerLabel,
                new Region() {
                    {
                        setPrefWidth(20);
                    }
                },
                studentInfoLabel);
        mainLayout.setTop(topBar);

        VBox leftPane = new VBox();
        leftPane.setPadding(new Insets(10));
        leftPane.setSpacing(10);
        VBox.setVgrow(leftPane, Priority.ALWAYS);

        Label problemsTitle = new Label("PROBLEMS");
        problemsTitle.setFont(Theme.font(11, FontWeight.BOLD));
        problemsTitle.setTextFill(Theme.textSecondary());

        problemListView = new ListView<>();
        problemListView.setPrefHeight(150);
        problemListView.setStyle(
                "-fx-background-color: " + Theme.bgSecondaryHex() + "; " +
                        "-fx-control-inner-background: " + Theme.bgSecondaryHex() + "; " +
                        "-fx-background-insets: 0; " +
                        "-fx-border-color: " + Theme.borderColorHex() + "; " +
                        "-fx-border-radius: 4;");
        problemListView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(ProblemResponse problem, boolean empty) {
                super.updateItem(problem, empty);
                if (empty || problem == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    String tag = problem.questionType() != null ? "[" + problem.questionType().name() + "] " : "[CODING] ";
                    setText(tag + problem.title() + " (" + problem.maxMarks() + "m)");
                    setTextFill(Theme.textPrimary());
                    setFont(Theme.font(12, FontWeight.BOLD));
                    setStyle("-fx-background-color: " + Theme.bgSecondaryHex() + "; -fx-padding: 8 12;");
                }
            }
        });

        problemListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                switchProblem(newVal);
            }
        });

        Label statementTitle = new Label("PROBLEM STATEMENT");
        statementTitle.setFont(Theme.font(11, FontWeight.BOLD));
        statementTitle.setTextFill(Theme.textSecondary());

        descriptionWebView = new WebView();
        descriptionWebView.setStyle("-fx-background-color: " + Theme.bgPrimaryHex() + ";");
        VBox.setVgrow(descriptionWebView, Priority.ALWAYS);

        leftPane.getChildren().addAll(problemsTitle, problemListView, statementTitle, descriptionWebView);

        VBox rightPane = new VBox();
        rightPane.setPadding(new Insets(10));
        rightPane.setSpacing(10);
        VBox.setVgrow(rightPane, Priority.ALWAYS);

        editorTitle = new Label("CODE EDITOR (JAVA)");
        editorTitle.setFont(Theme.font(11, FontWeight.BOLD));
        editorTitle.setTextFill(Theme.textSecondary());

        editorWebView = new WebView();
        editorWebView.setMinHeight(300);

        editorWebView.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == javafx.concurrent.Worker.State.SUCCEEDED) {
                editorLoaded = true;
                try {
                    editorWebView.getEngine().executeScript("setTheme('" + (Theme.isDark() ? "dark" : "light") + "')");
                } catch (Exception ignored) {
                }
                if (currentProblem != null && getQuestionType(currentProblem) == QuestionType.CODING) {
                    loadCodeToEditor(getCodeForProblem(currentProblem));
                }
            }
        });

        URL editorUrl = getClass().getResource("/editor/editor.html");
        if (editorUrl != null) {
            editorWebView.getEngine().load(editorUrl.toExternalForm());
        }

        // Written Answer Workspace
        writtenContainer = new VBox(8);
        writtenContainer.setPadding(new Insets(10));
        writtenContainer.setStyle("-fx-background-color: " + Theme.bgSecondaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 4; -fx-background-radius: 4;");
        writtenAnswerArea = new TextArea();
        writtenAnswerArea.setWrapText(true);
        writtenAnswerArea.setPromptText("Type your written answer here...");
        writtenAnswerArea.setStyle(String.format(
                "-fx-control-inner-background: %s; -fx-text-fill: %s; -fx-font-family: 'JetBrains Mono', monospace; -fx-font-size: 13px; -fx-background-color: %s;",
                Theme.bgPrimaryHex(), Theme.textPrimaryHex(), Theme.bgPrimaryHex()));
        VBox.setVgrow(writtenAnswerArea, Priority.ALWAYS);
        wordCountLabel = new Label("Words: 0");
        wordCountLabel.setFont(Theme.font(11, FontWeight.NORMAL));
        wordCountLabel.setTextFill(Theme.textSecondary());
        writtenAnswerArea.textProperty().addListener((obs, oldText, newText) -> updateWordCountLabel(newText));
        writtenContainer.getChildren().addAll(writtenAnswerArea, wordCountLabel);
        writtenContainer.setVisible(false);
        writtenContainer.setManaged(false);

        // MCQ Workspace
        mcqContainer = new VBox(12);
        mcqContainer.setPadding(new Insets(16));
        mcqContainer.setStyle("-fx-background-color: " + Theme.bgSecondaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 4; -fx-background-radius: 4;");
        Label mcqHint = new Label("Select one option:");
        mcqHint.setFont(Theme.font(12, FontWeight.BOLD));
        mcqHint.setTextFill(Theme.textSecondary());
        mcqOptionsBox = new VBox(10);
        mcqToggleGroup = new ToggleGroup();
        mcqContainer.getChildren().addAll(mcqHint, mcqOptionsBox);
        mcqContainer.setVisible(false);
        mcqContainer.setManaged(false);

        workspaceStack = new StackPane(editorWebView, writtenContainer, mcqContainer);
        VBox.setVgrow(workspaceStack, Priority.ALWAYS);

        VBox submissionPanel = new VBox(10);
        submissionPanel.setPadding(new Insets(12));
        submissionPanel.setStyle(
                "-fx-background-color: " + Theme.bgSecondaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 4; -fx-background-radius: 4;");

        HBox controlBox = new HBox(12);
        controlBox.setAlignment(Pos.CENTER_LEFT);

        saveLocalButton = new Button("Save Answer");
        saveLocalButton.setFont(Theme.font(12, FontWeight.BOLD));
        saveLocalButton.setMinHeight(36);
        saveLocalButton.setStyle(
                "-fx-background-color: transparent; -fx-text-fill: " + Theme.textPrimaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 4; -fx-background-radius: 4; -fx-cursor: hand;");
        saveLocalButton.setOnAction(e -> handleSaveLocal());

        submitButton = new Button("Submit Entire Exam");
        submitButton.setFont(Theme.font(13, FontWeight.BOLD));
        submitButton.setMinWidth(160);
        submitButton.setMinHeight(36);
        submitButton.setStyle(
                "-fx-background-color: " + Theme.accentHex() + "; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
        submitButton.setOnAction(e -> handleSubmit());

        statusLabel = new Label("Select a question to begin. Answers are saved locally until final submission.");
        statusLabel.setFont(Theme.font(12, FontWeight.NORMAL));
        statusLabel.setTextFill(Theme.textSecondary());

        controlBox.getChildren().addAll(saveLocalButton, submitButton, statusLabel);

        verdictContainer = new VBox(5);
        verdictContainer.setVisible(false);
        verdictContainer.setManaged(false);

        submissionPanel.getChildren().addAll(controlBox, verdictContainer);
        rightPane.getChildren().addAll(editorTitle, workspaceStack, submissionPanel);

        SplitPane splitPane = new SplitPane();
        splitPane.setOrientation(Orientation.HORIZONTAL);
        splitPane.getItems().addAll(leftPane, rightPane);
        splitPane.setDividerPositions(0.4);
        splitPane.setStyle("-fx-background-color: #121212; -fx-box-border: transparent;");

        mainLayout.setCenter(splitPane);

        blockOverlay = new VBox(20);
        blockOverlay.setStyle("-fx-background-color: rgba(18, 18, 18, 0.95);");
        blockOverlay.setAlignment(Pos.CENTER);
        blockLabel = new Label("Please disconnect additional monitors or external storage before continuing.");
        blockLabel.setFont(Theme.font(18, FontWeight.BOLD));
        blockLabel.setTextFill(Theme.danger());
        blockOverlay.getChildren().add(blockLabel);
        blockOverlay.setVisible(false);
        blockOverlay.setManaged(false);

        this.getChildren().addAll(mainLayout, blockOverlay);

        this.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                setupSceneFilters(newScene);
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
                    stage.setFullScreenExitHint("");
                    stage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH);
                    stage.setFullScreen(true);

                    stage.setOnCloseRequest(event -> {
                        event.consume();
                        fireViolation("CLOSE_ATTEMPT", "Attempted to close the application window.");
                    });
                }
            }
        });

        editorWebView.setContextMenuEnabled(false);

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
        loadLocalDrafts();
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
                    statusLabel.setText("Error loading questions: " + ex.getMessage());
                    statusLabel.setTextFill(Theme.danger());
                });
            }
        }).start();
    }

    private QuestionType getQuestionType(ProblemResponse p) {
        return p != null && p.questionType() != null ? p.questionType() : QuestionType.CODING;
    }

    private void updateWordCountLabel(String text) {
        String trimmed = text == null ? "" : text.trim();
        int words = trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
        if (currentProblem != null && currentProblem.wordLimit() != null) {
            wordCountLabel.setText("Words: " + words + " / " + currentProblem.wordLimit());
            wordCountLabel.setTextFill(words > currentProblem.wordLimit() ? Theme.warning() : Theme.textSecondary());
        } else {
            wordCountLabel.setText("Words: " + words);
            wordCountLabel.setTextFill(Theme.textSecondary());
        }
    }

    private String getCurrentAnswerFromUi() {
        if (currentProblem == null) return "";
        return switch (getQuestionType(currentProblem)) {
            case WRITTEN -> writtenAnswerArea.getText() != null ? writtenAnswerArea.getText() : "";
            case MCQ -> {
                Toggle selected = mcqToggleGroup.getSelectedToggle();
                yield selected != null && selected.getUserData() != null ? selected.getUserData().toString() : "";
            }
            default -> getCodeFromEditor();
        };
    }

    private String getCurrentLanguageForProblem(ProblemResponse p) {
        return switch (getQuestionType(p)) {
            case WRITTEN -> "TEXT";
            case MCQ -> "MCQ";
            default -> "java";
        };
    }

    private void loadAnswerIntoActiveWorkspace(ProblemResponse problem, String content) {
        QuestionType type = getQuestionType(problem);
        if (type == QuestionType.CODING) {
            if (editorLoaded) {
                loadCodeToEditor(content);
            }
        } else if (type == QuestionType.WRITTEN) {
            writtenAnswerArea.setText(content != null ? content : "");
            updateWordCountLabel(content);
        } else if (type == QuestionType.MCQ) {
            mcqOptionsBox.getChildren().clear();
            mcqToggleGroup.getToggles().clear();
            List<String> options = List.of();
            if (problem.optionsJson() != null && !problem.optionsJson().isBlank()) {
                try {
                    options = objectMapper.readValue(problem.optionsJson(), new TypeReference<List<String>>() {});
                } catch (Exception ignored) {
                }
            }
            for (int i = 0; i < options.size(); i++) {
                RadioButton rb = new RadioButton(options.get(i));
                rb.setUserData(String.valueOf(i));
                rb.setToggleGroup(mcqToggleGroup);
                rb.setFont(Theme.font(13, FontWeight.NORMAL));
                rb.setTextFill(Theme.textPrimary());
                rb.setWrapText(true);
                rb.setPadding(new Insets(6, 10, 6, 10));
                if (content != null && content.trim().equals(String.valueOf(i))) {
                    rb.setSelected(true);
                }
                mcqOptionsBox.getChildren().add(rb);
            }
        }
    }

    private void switchProblem(ProblemResponse problem) {
        if (currentProblem != null) {
            problemDrafts.put(currentProblem.id(), getCurrentAnswerFromUi());
        }

        currentProblem = problem;
        QuestionType type = getQuestionType(problem);

        editorWebView.setVisible(type == QuestionType.CODING);
        editorWebView.setManaged(type == QuestionType.CODING);
        writtenContainer.setVisible(type == QuestionType.WRITTEN);
        writtenContainer.setManaged(type == QuestionType.WRITTEN);
        mcqContainer.setVisible(type == QuestionType.MCQ);
        mcqContainer.setManaged(type == QuestionType.MCQ);

        if (type == QuestionType.CODING) {
            editorTitle.setText("CODE EDITOR (JAVA)");
        } else if (type == QuestionType.WRITTEN) {
            editorTitle.setText("WRITTEN ANSWER (KEYBOARD)");
        } else {
            editorTitle.setText("MULTIPLE CHOICE QUESTION");
        }

        String metaLine = switch (type) {
            case WRITTEN -> String.format("Type: WRITTEN | Max Marks: %d%s",
                    problem.maxMarks(),
                    problem.wordLimit() != null ? " | Word Limit: " + problem.wordLimit() : "");
            case MCQ -> String.format("Type: MCQ | Max Marks: %d", problem.maxMarks());
            default -> String.format("Type: CODING | Max Marks: %d | Time Limit: %d ms | Memory Limit: %d MB",
                    problem.maxMarks(), problem.timeLimitMs(), problem.memoryLimitMb());
        };
        String constraintsSection = (problem.constraints() != null && !problem.constraints().isBlank())
                ? "<div class='section-title'>Instructions / Constraints:</div><pre>" + problem.constraints() + "</pre>"
                : "";

        String statementHtml = String.format(
                "<html>" +
                        "<head>" +
                        "<style>" +
                        "  body { background-color: %s; color: %s; font-family: 'JetBrains Mono', 'Fira Code', ui-monospace, monospace; padding: 12px; line-height: 1.5; font-size: 13px; margin: 0; }"
                        +
                        "  h2 { color: %s; margin-top: 0; font-size: 15px; font-weight: 700; }" +
                        "  pre { background-color: %s; padding: 8px 12px; border-radius: 4px; border: 1px solid %s; font-family: inherit; color: %s; overflow-x: auto; }"
                        +
                        "  .section-title { font-weight: bold; color: %s; margin-top: 12px; margin-bottom: 4px; font-size: 12px; }"
                        +
                        "  .meta { color: %s; font-size: 11px; margin-bottom: 12px; }" +
                        "  .statement { white-space: pre-wrap; }" +
                        "</style>" +
                        "</head>" +
                        "<body>" +
                        "  <h2>%s</h2>" +
                        "  <div class='meta'>%s</div>" +
                        "  <div class='statement'>%s</div>" +
                        "  %s" +
                        "</body>" +
                        "</html>",
                Theme.bgPrimaryHex(), Theme.textPrimaryHex(),
                Theme.accentHex(),
                Theme.bgSecondaryHex(), Theme.borderColorHex(), Theme.textPrimaryHex(),
                Theme.accentHex(),
                Theme.textSecondaryHex(),
                problem.title(),
                metaLine,
                problem.statement(),
                constraintsSection);
        descriptionWebView.getEngine().loadContent(statementHtml);

        loadAnswerIntoActiveWorkspace(problem, getCodeForProblem(problem));
        statusLabel.setText("Question: " + problem.title() + " (Saved locally)");
        statusLabel.setTextFill(Theme.textSecondary());
        hideVerdict();
    }

    private String getCodeForProblem(ProblemResponse problem) {
        if (problemDrafts.containsKey(problem.id())) {
            return problemDrafts.get(problem.id());
        }
        if (getQuestionType(problem) != QuestionType.CODING) {
            return "";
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
        } catch (Exception ignored) {
        }
    }

    private java.nio.file.Path getLocalBackupPath() {
        return java.nio.file.Path.of(
                System.getProperty("user.home"),
                ".aegis_shield",
                "drafts_exam_" + session.examId() + "_student_" + session.studentId() + ".json"
        );
    }

    private void saveLocalDrafts() {
        try {
            java.nio.file.Path path = getLocalBackupPath();
            java.nio.file.Files.createDirectories(path.getParent());
            objectMapper.writeValue(path.toFile(), problemDrafts);
        } catch (Exception ignored) {
        }
    }

    private void loadLocalDrafts() {
        try {
            java.nio.file.Path path = getLocalBackupPath();
            if (java.nio.file.Files.exists(path)) {
                Map<Long, String> loaded = objectMapper.readValue(
                        path.toFile(),
                        new TypeReference<Map<Long, String>>() {}
                );
                if (loaded != null) {
                    problemDrafts.putAll(loaded);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void deleteLocalDrafts() {
        try {
            java.nio.file.Files.deleteIfExists(getLocalBackupPath());
        } catch (Exception ignored) {
        }
    }

    private void handleSaveLocal() {
        if (currentProblem == null || isSubmitted) return;
        problemDrafts.put(currentProblem.id(), getCurrentAnswerFromUi());
        saveLocalDrafts();
        statusLabel.setText("Saved locally for: " + currentProblem.title());
        statusLabel.setTextFill(Theme.success());
    }

    private void handleSubmit() {
        if (isSubmitted) return;
        if (currentProblem != null) {
            problemDrafts.put(currentProblem.id(), getCurrentAnswerFromUi());
            saveLocalDrafts();
        }
        List<ProblemResponse> allProblems = problemListView.getItems();
        long answeredCount = allProblems.stream()
                .filter(p -> {
                    String ans = problemDrafts.getOrDefault(p.id(), "");
                    return ans != null && !ans.trim().isEmpty();
                })
                .count();

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Submit Entire Exam");
        confirm.setHeaderText("Finalize & Submit Exam Paper?");
        confirm.setContentText(String.format(
                "You have answered %d of %d questions.\nOnce submitted, you cannot edit your answers.",
                answeredCount, allProblems.size()));
        var choice = confirm.showAndWait();
        if (choice.isEmpty() || choice.get() != ButtonType.OK) {
            return;
        }
        submitEntireExam(false);
    }

    private void submitEntireExam(boolean autosubmit) {
        if (isSubmitted) return;
        isSubmitted = true;

        if (clientTickTimeline != null) clientTickTimeline.stop();
        if (autosaveTimeline != null) autosaveTimeline.stop();
        if (stompClient != null) stompClient.disconnect();

        if (currentProblem != null) {
            problemDrafts.put(currentProblem.id(), getCurrentAnswerFromUi());
        }

        saveLocalButton.setDisable(true);
        submitButton.setDisable(true);
        submitButton.setText("Submitting Paper...");
        statusLabel.setText("Submitting entire exam paper to server...");
        statusLabel.setTextFill(Theme.textSecondary());

        writtenAnswerArea.setEditable(false);
        if (editorLoaded) {
            try {
                editorWebView.getEngine().executeScript(
                        "document.getElementById('editor').readOnly = true; document.getElementById('editor').disabled = true;");
            } catch (Exception ignored) {
            }
        }

        List<BatchSubmissionRequest.AnswerItem> items = problemListView.getItems().stream()
                .map(p -> new BatchSubmissionRequest.AnswerItem(
                        p.id(),
                        getCurrentLanguageForProblem(p),
                        problemDrafts.getOrDefault(p.id(), getCodeForProblem(p))
                ))
                .toList();

        BatchSubmissionRequest request = new BatchSubmissionRequest(
                session.studentId(),
                session.examId(),
                autosubmit,
                items
        );

        new Thread(() -> {
            try {
                if (anomalyDetectorService != null) {
                    anomalyDetectorService.uploadAllPendingClips();
                }
                BatchSubmissionResponse response = httpClientService.submitBatch(request);
                deleteLocalDrafts();
                Platform.runLater(() -> {
                    submitButton.setText("Exam Submitted");
                    statusLabel.setText("Exam submitted (" + response.submittedCount() + " questions recorded).");
                    statusLabel.setTextFill(Theme.success());
                    verdictContainer.getChildren().clear();
                    Label doneLabel = new Label("FINAL SUBMISSION COMPLETE — " + response.message());
                    doneLabel.setFont(Theme.font(13, FontWeight.BOLD));
                    doneLabel.setTextFill(Theme.success());
                    verdictContainer.getChildren().add(doneLabel);
                    verdictContainer.setVisible(true);
                    verdictContainer.setManaged(true);

                    Alert alert = new Alert(Alert.AlertType.INFORMATION);
                    alert.setTitle("Exam Submitted");
                    alert.setHeaderText(autosubmit ? "Exam Time's Up — Auto-Submitted" : "Exam Paper Submitted");
                    alert.setContentText("All " + response.submittedCount() + " question responses have been sent to the server for evaluation.");
                    alert.showAndWait();
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    isSubmitted = false;
                    saveLocalButton.setDisable(false);
                    submitButton.setDisable(false);
                    submitButton.setText("Submit Entire Exam");
                    statusLabel.setText("Batch submission failed: " + ex.getMessage());
                    statusLabel.setTextFill(Theme.danger());
                });
            }
        }, "batch-submit-thread").start();
    }

    private void displayVerdict(SubmissionResponse response) {
        submitButton.setDisable(false);
        submitButton.setText("Submit Code");

        verdictContainer.getChildren().clear();

        Label verdictLabel = new Label("VERDICT: " + response.verdict() + " (Score: " + response.score() + ")");
        verdictLabel.setFont(Theme.font(14, FontWeight.BOLD));

        Color color;
        switch (response.verdict()) {
            case AC:
            case GRADED:
                color = Theme.success();
                statusLabel.setText(response.diagnostic() != null ? response.diagnostic() : "Accepted!");
                statusLabel.setTextFill(color);
                break;
            case SUBMITTED:
                color = Theme.accent();
                statusLabel.setText("Answer saved & queued for teacher grading.");
                statusLabel.setTextFill(color);
                break;
            case TLE:
            case MLE:
                color = Theme.warning();
                statusLabel.setText("Limit exceeded: " + response.diagnostic());
                statusLabel.setTextFill(color);
                break;
            case CE:
                color = Theme.danger();
                statusLabel.setText("Compilation failed.");
                statusLabel.setTextFill(color);
                break;
            default:
                color = Theme.danger();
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
            diagArea.setStyle(String.format(
                    "-fx-control-inner-background: %s; " +
                            "-fx-text-fill: %s; " +
                            "-fx-font-family: 'JetBrains Mono', monospace; " +
                            "-fx-font-size: 12px; " +
                            "-fx-background-color: %s;",
                    Theme.bgPrimaryHex(), Theme.dangerHex(), Theme.bgPrimaryHex()));
            verdictContainer.getChildren().add(diagArea);
        }

        if (response.testCases() != null && !response.testCases().isEmpty()) {
            Label casesTitle = new Label("Test Cases:");
            casesTitle.setFont(Theme.font(11, FontWeight.BOLD));
            casesTitle.setTextFill(Theme.textSecondary());
            verdictContainer.getChildren().add(casesTitle);

            HBox casesBox = new HBox(8);
            casesBox.setPadding(new Insets(5, 0, 5, 0));
            for (SubmissionResponse.TestCaseResult tc : response.testCases()) {
                Label tcLabel = new Label("Case " + tc.caseIndex() + ": " + tc.verdict());
                tcLabel.setFont(Theme.font(11, FontWeight.BOLD));
                tcLabel.setPadding(new Insets(3, 8, 3, 8));
                String tcBg = tc.passed() ? "rgba(63, 185, 80, 0.15)" : "rgba(248, 81, 73, 0.15)";
                String tcBorder = tc.passed() ? Theme.successHex() : Theme.dangerHex();
                String tcText = tc.passed() ? Theme.successHex() : Theme.dangerHex();
                tcLabel.setStyle(String.format(
                        "-fx-background-color: %s; -fx-text-fill: %s; -fx-border-color: %s; -fx-border-radius: 4; -fx-background-radius: 4;",
                        tcBg, tcText, tcBorder));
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
        String wsUrl = HttpClientService.getWsBaseUrl() + "/ws/exam/" + session.examId();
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
        autosaveTimeline = new Timeline(new KeyFrame(Duration.seconds(15), e -> {
            if (currentProblem != null && remainingSeconds > 0 && !isSubmitted) {
                problemDrafts.put(currentProblem.id(), getCurrentAnswerFromUi());
                saveLocalDrafts();
            }
        }));
        autosaveTimeline.setCycleCount(Timeline.INDEFINITE);
        autosaveTimeline.play();
    }

    private void triggerForcedSubmit() {
        submitEntireExam(true);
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
        } catch (Exception ignored) {
        }
        System.out.println("Client Lockdown Config - devMode: " + devMode + ", shutdownEnabled: " + shutdownEnabled
                + ", blacklist: " + blacklist);
    }

    private void setupSceneFilters(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            boolean isMacMeta = System.getProperty("os.name").toLowerCase().contains("mac") && event.isMetaDown();
            String code = event.getCode().toString();

            if (!devMode && event.getCode() == KeyCode.ESCAPE) {
                event.consume();
            }

            if (event.isControlDown() && event.isShiftDown() && event.isAltDown() && event.getCode() == KeyCode.Q) {
                System.out.println("Developer backdoor escape triggered.");
                cleanup();
                Platform.exit();
                System.exit(0);
            }

            if (!devMode && (isMacMeta || event.isControlDown()) && "V".equals(code)) {
                event.consume();
                fireViolation("CLIPBOARD_PASTE", "Attempted clipboard paste shortcut");
                statusLabel.setText("Paste action is locked during exam.");
                statusLabel.setTextFill(Color.web("#cf6679"));
            }

            if (!devMode && isMacMeta && ("M".equals(code) || "H".equals(code) || "Q".equals(code))) {
                event.consume();
                fireViolation("SHORTCUT_ATTEMPT", "Attempted system shortcut: Cmd+" + code);
            }
        });
    }

    private void startMonitorCheck() {
        monitorCheckTimeline = new Timeline(new KeyFrame(Duration.seconds(10), e -> {
            int monitorCount = Screen.getScreens().size();
            List<String> externalDrives = SystemCheckUtil.detectExternalStorage();
            if (monitorCount > 1) {
                blockLabel.setText("Please disconnect additional monitors before continuing.");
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
            } else if (!externalDrives.isEmpty()) {
                blockLabel.setText("External storage detected (" + String.join(", ", externalDrives) + "). Disconnect USB drives immediately.");
                blockOverlay.setVisible(true);
                blockOverlay.setManaged(true);
                fireViolation("EXTERNAL_STORAGE", "External storage mounted: " + String.join(", ", externalDrives));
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
            } catch (Exception ignored) {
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
            } catch (InterruptedException ignored) {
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
            } else {
                Runtime.getRuntime().exec(new String[] { "systemctl", "poweroff" });
            }
        } catch (Exception e) {
            System.err.println("Failed to execute system shutdown command: " + e.getMessage());
        }
    }
}
