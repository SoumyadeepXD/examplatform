package com.clgexam.client.ui;

import com.clgexam.common.dto.QrLoginResponse;
import com.clgexam.client.service.HttpClientService;
import com.clgexam.client.service.WebcamService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.FontWeight;

import java.util.Properties;
import java.io.InputStream;

public class LoginView extends VBox {

    private final TextField examIdField;
    private final TextField fallbackField;
    private final Label statusLabel;
    private final Button fallbackButton;
    private final Button themeToggleButton;
    private final ImageView cameraPreview;
    private final StackPane cameraContainer;
    private final Label titleLabel;
    private final Label subtitleLabel;
    private final Label examIdLabel;
    private final Label fallbackHeaderLabel;
    private final Label cameraPlaceholder;

    private final HttpClientService httpClientService;
    private final LoginCallback callback;
    private WebcamService webcamService;
    private String institutionName = "IEM-UEM";

    public interface LoginCallback {
        void onLoginSuccess(QrLoginResponse response);
    }

    public LoginView(HttpClientService httpClientService, LoginCallback callback) {
        this.httpClientService = httpClientService;
        this.callback = callback;
        
        loadConfig();

        this.setAlignment(Pos.CENTER);
        this.setSpacing(14);
        this.setPadding(new Insets(20));

        // Top bar with Theme toggle button
        HBox topBar = new HBox();
        topBar.setAlignment(Pos.CENTER_RIGHT);
        topBar.setMaxWidth(340);
        themeToggleButton = new Button("[Theme: Dark]");
        themeToggleButton.setOnAction(e -> toggleTheme());
        topBar.getChildren().add(themeToggleButton);

        // Header Title
        titleLabel = new Label("AEGIS SHIELD");
        titleLabel.setFont(Theme.font(20, FontWeight.BOLD));

        subtitleLabel = new Label("Scan your " + institutionName + " ID QR card to login");
        subtitleLabel.setFont(Theme.font(12, FontWeight.NORMAL));

        VBox headerBox = new VBox(4, titleLabel, subtitleLabel);
        headerBox.setAlignment(Pos.CENTER);

        // Exam ID box
        VBox examIdBox = new VBox(4);
        examIdBox.setMaxWidth(340);
        examIdBox.setAlignment(Pos.CENTER_LEFT);
        examIdLabel = new Label("Exam ID");
        examIdLabel.setFont(Theme.font(11, FontWeight.BOLD));
        examIdField = createStyledTextField("Exam ID (e.g. 1)");
        examIdField.setText("1");
        examIdBox.getChildren().addAll(examIdLabel, examIdField);

        // Camera Preview StackPane
        cameraContainer = new StackPane();
        cameraContainer.setMinWidth(340);
        cameraContainer.setMinHeight(220);
        cameraContainer.setMaxSize(340, 220);

        cameraPreview = new ImageView();
        cameraPreview.setFitWidth(340);
        cameraPreview.setFitHeight(220);
        cameraPreview.setPreserveRatio(true);

        cameraPlaceholder = new Label("Initializing camera...");
        cameraPlaceholder.setFont(Theme.font(12, FontWeight.NORMAL));

        cameraContainer.getChildren().addAll(cameraPlaceholder, cameraPreview);

        // Status Label
        statusLabel = new Label("Starting camera preview...");
        statusLabel.setFont(Theme.font(12, FontWeight.BOLD));
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(340);
        statusLabel.setAlignment(Pos.CENTER);

        // Fallback Section
        VBox fallbackBox = new VBox(6);
        fallbackBox.setMaxWidth(340);
        fallbackBox.setAlignment(Pos.CENTER);

        fallbackHeaderLabel = new Label("Alternative Fallback");
        fallbackHeaderLabel.setFont(Theme.font(11, FontWeight.BOLD));

        fallbackField = createStyledTextField("Or paste QR text manually...");
        fallbackButton = new Button("Submit Manual Text");
        fallbackButton.setMinWidth(340);
        fallbackButton.setMinHeight(36);
        fallbackButton.setFont(Theme.font(12, FontWeight.BOLD));
        fallbackButton.setOnAction(e -> handleManualFallback());

        fallbackBox.getChildren().addAll(
                fallbackHeaderLabel,
                fallbackField,
                fallbackButton
        );

        this.getChildren().addAll(topBar, headerBox, examIdBox, cameraContainer, statusLabel, fallbackBox);

        applyTheme();
        initializeWebcam(cameraPlaceholder);
    }

    private void toggleTheme() {
        Theme.setMode(Theme.isDark() ? Theme.Mode.LIGHT : Theme.Mode.DARK);
        applyTheme();
    }

    private void applyTheme() {
        this.setStyle("-fx-background-color: " + Theme.bgPrimaryHex() + ";");
        
        themeToggleButton.setText(Theme.isDark() ? "[Theme: Dark]" : "[Theme: Light]");
        themeToggleButton.setFont(Theme.font(11, FontWeight.NORMAL));
        themeToggleButton.setStyle(
                "-fx-background-color: transparent; " +
                "-fx-text-fill: " + Theme.textSecondaryHex() + "; " +
                "-fx-border-color: " + Theme.borderColorHex() + "; " +
                "-fx-border-radius: 4; " +
                "-fx-cursor: hand;"
        );

        titleLabel.setTextFill(Theme.accent());
        subtitleLabel.setTextFill(Theme.textSecondary());
        examIdLabel.setTextFill(Theme.textSecondary());
        fallbackHeaderLabel.setTextFill(Theme.textSecondary());
        cameraPlaceholder.setTextFill(Theme.textSecondary());
        statusLabel.setTextFill(Theme.textSecondary());

        cameraContainer.setStyle(
                "-fx-background-color: " + Theme.bgSecondaryHex() + "; " +
                "-fx-border-color: " + Theme.borderColorHex() + "; " +
                "-fx-border-radius: 6; " +
                "-fx-background-radius: 6; " +
                "-fx-border-width: 1;"
        );

        updateTextFieldStyle(examIdField);
        updateTextFieldStyle(fallbackField);
        updateButtonStyle(fallbackButton);
    }

    private TextField createStyledTextField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setMinHeight(36);
        tf.setMinWidth(340);
        tf.setFont(Theme.font(12));
        tf.focusedProperty().addListener((obs, oldVal, newVal) -> updateTextFieldStyle(tf));
        return tf;
    }

    private void updateTextFieldStyle(TextField tf) {
        String border = tf.isFocused() ? Theme.accentHex() : Theme.borderColorHex();
        tf.setStyle(
                "-fx-background-color: " + Theme.bgPrimaryHex() + "; " +
                "-fx-text-fill: " + Theme.textPrimaryHex() + "; " +
                "-fx-prompt-text-fill: " + Theme.textSecondaryHex() + "; " +
                "-fx-border-color: " + border + "; " +
                "-fx-border-radius: 4; " +
                "-fx-background-radius: 4;"
        );
    }

    private void updateButtonStyle(Button btn) {
        btn.setStyle(
                "-fx-background-color: " + Theme.accentHex() + "; " +
                "-fx-text-fill: #ffffff; " +
                "-fx-background-radius: 4; " +
                "-fx-cursor: hand;"
        );
    }

    private void initializeWebcam(Label placeholder) {
        webcamService = new WebcamService(
                image -> cameraPreview.setImage(image),
                qrText -> handleQrLogin(qrText)
        );

        new Thread(() -> {
            boolean success = webcamService.start();
            Platform.runLater(() -> {
                if (success) {
                    placeholder.setVisible(false);
                    statusLabel.setText("Align your ID card QR in front of the camera.");
                    statusLabel.setTextFill(Theme.textSecondary());
                } else {
                    placeholder.setText("No webcam detected.");
                    placeholder.setTextFill(Theme.danger());
                    statusLabel.setText("Webcam unavailable. Use the fallback login below.");
                    statusLabel.setTextFill(Theme.danger());
                }
            });
        }, "webcam-init-thread").start();
    }

    private void handleQrLogin(String rawPayload) {
        String examIdStr = examIdField.getText().trim();
        if (examIdStr.isEmpty()) {
            statusLabel.setText("Please enter an Exam ID first.");
            statusLabel.setTextFill(Theme.danger());
            new Thread(() -> {
                webcamService.stop();
                webcamService.start();
            }).start();
            return;
        }

        Long examId;
        try {
            examId = Long.parseLong(examIdStr);
        } catch (NumberFormatException e) {
            statusLabel.setText("Exam ID must be a numeric ID.");
            statusLabel.setTextFill(Theme.danger());
            new Thread(() -> {
                webcamService.stop();
                webcamService.start();
            }).start();
            return;
        }

        statusLabel.setText("QR detected! Logging in...");
        statusLabel.setTextFill(Theme.success());

        loginWithPayload(rawPayload, examId, true);
    }

    private void handleManualFallback() {
        String payload = fallbackField.getText().trim();
        String examIdStr = examIdField.getText().trim();

        if (payload.isEmpty() || examIdStr.isEmpty()) {
            statusLabel.setText("Exam ID and manual fallback text are required.");
            statusLabel.setTextFill(Theme.danger());
            return;
        }

        Long examId;
        try {
            examId = Long.parseLong(examIdStr);
        } catch (NumberFormatException e) {
            statusLabel.setText("Exam ID must be a numeric ID.");
            statusLabel.setTextFill(Theme.danger());
            return;
        }

        fallbackButton.setDisable(true);
        fallbackButton.setText("Logging in...");
        statusLabel.setText("Authenticating manual payload...");
        statusLabel.setTextFill(Theme.textSecondary());

        loginWithPayload(payload, examId, false);
    }

    private void loginWithPayload(String rawPayload, Long examId, boolean isCameraFlow) {
        String[] fields = rawPayload.split("\\|");
        if (fields.length != 4) {
            statusLabel.setText("Unrecognized ID card format");
            statusLabel.setTextFill(Theme.danger());
            resetLoginButtons(isCameraFlow);
            return;
        }

        new Thread(() -> {
            try {
                if (isCameraFlow) {
                    webcamService.stop();
                }
                QrLoginResponse response = httpClientService.loginQr(rawPayload, examId);
                
                Platform.runLater(() -> {
                    statusLabel.setText("Login Success!");
                    statusLabel.setTextFill(Theme.success());
                    callback.onLoginSuccess(response);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    String cleanError = ex.getMessage();
                    if (cleanError.contains("Unrecognized ID card format")) {
                        statusLabel.setText("Unrecognized ID card format");
                    } else if (cleanError.contains("ID not recognized")) {
                        statusLabel.setText("ID not recognized");
                    } else if (cleanError.contains("Not enrolled")) {
                        statusLabel.setText("Not enrolled in this exam");
                    } else {
                        statusLabel.setText(cleanError);
                    }
                    statusLabel.setTextFill(Theme.danger());
                    resetLoginButtons(isCameraFlow);
                });
            }
        }).start();
    }

    private void resetLoginButtons(boolean isCameraFlow) {
        Platform.runLater(() -> {
            fallbackButton.setDisable(false);
            fallbackButton.setText("Submit Manual Text");
            if (isCameraFlow) {
                new Thread(() -> {
                    webcamService.stop();
                    webcamService.start();
                }).start();
            }
        });
    }

    public WebcamService getWebcamService() {
        return webcamService;
    }

    public void stopCamera() {
        if (webcamService != null) {
            webcamService.stop();
        }
    }
    
    private void loadConfig() {
        Properties props = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/client.properties")) {
            if (in != null) {
                props.load(in);
                this.institutionName = props.getProperty("institution.name", "IEM-UEM");
            }
        } catch (Exception e) {
            // Use defaults
        }
    }
}
