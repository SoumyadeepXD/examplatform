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
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.Properties;
import java.io.InputStream;

public class LoginView extends VBox {

    private final TextField examIdField;
    private final TextField fallbackField;
    private final Label statusLabel;
    private final Button fallbackButton;
    private final ImageView cameraPreview;
    private final StackPane cameraContainer;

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

        // Styling the view
        this.setAlignment(Pos.CENTER);
        this.setSpacing(15);
        this.setPadding(new Insets(25));
        this.setStyle("-fx-background-color: #121212;");

        // Header Title
        Label titleLabel = new Label("Aegis Shield");
        titleLabel.setFont(Font.font("System", FontWeight.BOLD, 24));
        titleLabel.setTextFill(Color.web("#e0e0e0"));

        Label subtitleLabel = new Label("Scan your " + institutionName + " ID QR card to login");
        subtitleLabel.setFont(Font.font("System", FontWeight.NORMAL, 13));
        subtitleLabel.setTextFill(Color.web("#888888"));

        VBox headerBox = new VBox(4, titleLabel, subtitleLabel);
        headerBox.setAlignment(Pos.CENTER);

        // Exam ID box
        VBox examIdBox = new VBox(5);
        examIdBox.setMaxWidth(320);
        examIdBox.setAlignment(Pos.CENTER_LEFT);
        Label examIdLabel = new Label("Exam ID");
        examIdLabel.setTextFill(Color.web("#aaaaaa"));
        examIdLabel.setFont(Font.font(11));
        examIdField = createStyledTextField("Exam ID (e.g. 1)");
        examIdField.setText("1"); // Default to 1 for ease of testing
        examIdBox.getChildren().addAll(examIdLabel, examIdField);

        // Camera Preview StackPane
        cameraContainer = new StackPane();
        cameraContainer.setMinWidth(320);
        cameraContainer.setMinHeight(240);
        cameraContainer.setMaxSize(320, 240);
        cameraContainer.setStyle("-fx-background-color: #1e1e1e; -fx-border-color: #333333; -fx-border-radius: 8; -fx-background-radius: 8; -fx-border-width: 1;");

        cameraPreview = new ImageView();
        cameraPreview.setFitWidth(320);
        cameraPreview.setFitHeight(240);
        cameraPreview.setPreserveRatio(true);

        Label cameraPlaceholder = new Label("Initializing camera...");
        cameraPlaceholder.setTextFill(Color.web("#888888"));
        cameraPlaceholder.setFont(Font.font("System", FontWeight.NORMAL, 13));

        cameraContainer.getChildren().addAll(cameraPlaceholder, cameraPreview);

        // Status Label
        statusLabel = new Label("Starting camera preview...");
        statusLabel.setFont(Font.font("System", FontWeight.BOLD, 12));
        statusLabel.setTextFill(Color.web("#aaaaaa"));
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(320);
        statusLabel.setAlignment(Pos.CENTER);

        // Fallback Section
        VBox fallbackBox = new VBox(8);
        fallbackBox.setMaxWidth(320);
        fallbackBox.setAlignment(Pos.CENTER);

        fallbackField = createStyledTextField("Or paste QR text manually...");
        fallbackButton = new Button("Submit Manual Text");
        fallbackButton.setMinWidth(320);
        fallbackButton.setMinHeight(36);
        fallbackButton.setFont(Font.font("System", FontWeight.BOLD, 12));
        fallbackButton.setStyle(
                "-fx-background-color: #03dac6; " +
                "-fx-text-fill: #121212; " +
                "-fx-background-radius: 4; " +
                "-fx-cursor: hand;"
        );
        fallbackButton.setOnAction(e -> handleManualFallback());

        fallbackButton.setOnMouseEntered(e -> {
            if (!fallbackButton.isDisable()) {
                fallbackButton.setStyle("-fx-background-color: #01b4a2; -fx-text-fill: #121212; -fx-background-radius: 4; -fx-cursor: hand;");
            }
        });
        fallbackButton.setOnMouseExited(e -> {
            if (!fallbackButton.isDisable()) {
                fallbackButton.setStyle("-fx-background-color: #03dac6; -fx-text-fill: #121212; -fx-background-radius: 4; -fx-cursor: hand;");
            }
        });

        fallbackBox.getChildren().addAll(
                new Label("Alternative Fallback") {{ setTextFill(Color.web("#888888")); setFont(Font.font(11)); }},
                fallbackField,
                fallbackButton
        );

        this.getChildren().addAll(headerBox, examIdBox, cameraContainer, statusLabel, fallbackBox);

        initializeWebcam(cameraPlaceholder);
    }

    private TextField createStyledTextField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setMinHeight(36);
        tf.setMinWidth(320);
        tf.setStyle(
                "-fx-background-color: #1e1e1e; " +
                "-fx-text-fill: #ffffff; " +
                "-fx-prompt-text-fill: #666666; " +
                "-fx-border-color: #333333; " +
                "-fx-border-radius: 4; " +
                "-fx-background-radius: 4;"
        );
        tf.focusedProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                tf.setStyle(
                        "-fx-background-color: #1e1e1e; " +
                        "-fx-text-fill: #ffffff; " +
                        "-fx-prompt-text-fill: #666666; " +
                        "-fx-border-color: #03dac6; " +
                        "-fx-border-radius: 4; " +
                        "-fx-background-radius: 4;"
                );
            } else {
                tf.setStyle(
                        "-fx-background-color: #1e1e1e; " +
                        "-fx-text-fill: #ffffff; " +
                        "-fx-prompt-text-fill: #666666; " +
                        "-fx-border-color: #333333; " +
                        "-fx-border-radius: 4; " +
                        "-fx-background-radius: 4;"
                );
            }
        });
        return tf;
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
                    statusLabel.setTextFill(Color.web("#888888"));
                } else {
                    placeholder.setText("No webcam detected.");
                    placeholder.setTextFill(Color.web("#cf6679"));
                    statusLabel.setText("Webcam unavailable. Use the fallback login below.");
                    statusLabel.setTextFill(Color.web("#cf6679"));
                }
            });
        }, "webcam-init-thread").start();
    }

    private void handleQrLogin(String rawPayload) {
        String examIdStr = examIdField.getText().trim();
        if (examIdStr.isEmpty()) {
            statusLabel.setText("Please enter an Exam ID first.");
            statusLabel.setTextFill(Color.web("#cf6679"));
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
            statusLabel.setTextFill(Color.web("#cf6679"));
            new Thread(() -> {
                webcamService.stop();
                webcamService.start();
            }).start();
            return;
        }

        statusLabel.setText("QR detected! Logging in...");
        statusLabel.setTextFill(Color.web("#03dac6"));

        loginWithPayload(rawPayload, examId, true);
    }

    private void handleManualFallback() {
        String payload = fallbackField.getText().trim();
        String examIdStr = examIdField.getText().trim();

        if (payload.isEmpty() || examIdStr.isEmpty()) {
            statusLabel.setText("Exam ID and manual fallback text are required.");
            statusLabel.setTextFill(Color.web("#cf6679"));
            return;
        }

        Long examId;
        try {
            examId = Long.parseLong(examIdStr);
        } catch (NumberFormatException e) {
            statusLabel.setText("Exam ID must be a numeric ID.");
            statusLabel.setTextFill(Color.web("#cf6679"));
            return;
        }

        fallbackButton.setDisable(true);
        fallbackButton.setText("Logging in...");
        statusLabel.setText("Authenticating manual payload...");
        statusLabel.setTextFill(Color.web("#aaaaaa"));

        loginWithPayload(payload, examId, false);
    }

    private void loginWithPayload(String rawPayload, Long examId, boolean isCameraFlow) {
        String[] fields = rawPayload.split("\\|");
        if (fields.length != 4) {
            statusLabel.setText("Unrecognized ID card format");
            statusLabel.setTextFill(Color.web("#cf6679"));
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
                    statusLabel.setTextFill(Color.web("#03dac6"));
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
                    statusLabel.setTextFill(Color.web("#cf6679"));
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
