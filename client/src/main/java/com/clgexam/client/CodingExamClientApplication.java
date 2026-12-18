package com.clgexam.client;

import com.clgexam.client.service.HttpClientService;
import com.clgexam.client.service.WebcamService;
import com.clgexam.client.ui.ExamView;
import com.clgexam.client.ui.LoginView;
import com.clgexam.client.ui.PreCheckView;
import com.clgexam.client.ui.Theme;
import com.clgexam.client.ui.WaitingRoomView;
import com.clgexam.client.util.WindowsLockdownHelper;
import com.clgexam.common.dto.QrLoginResponse;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.InputStream;
import java.util.List;
import java.util.Properties;

public class CodingExamClientApplication extends Application {

    private HttpClientService httpClientService;
    private Stage primaryStage;
    private LoginView currentLoginView;
    private WaitingRoomView currentWaitingView;
    private ExamView currentExamView;
    private boolean devMode = false;
    private List<String> blacklist = List.of();
    private boolean proctorExitRequested = false;

    @Override
    public void start(Stage stage) {
        Theme.init();
        this.primaryStage = stage;
        this.httpClientService = new HttpClientService();

        loadConfig();

        // Always launch borderless (no Minimize, Maximize/Restore, or Close buttons)
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle("Aegis Shield");

        stage.iconifiedProperty().addListener((obs, wasIconified, isNowIconified) -> {
            if (isNowIconified && !proctorExitRequested) {
                Platform.runLater(() -> {
                    stage.setIconified(false);
                    enforceFullscreen();
                });
            }
        });

        stage.fullScreenProperty().addListener((obs, wasFs, isNowFs) -> {
            if (!isNowFs && !proctorExitRequested) {
                Platform.runLater(this::enforceFullscreen);
            }
        });

        stage.setOnCloseRequest(e -> {
            if (!proctorExitRequested) {
                e.consume();
            } else {
                cleanupAll();
            }
        });

        if (!devMode) {
            WindowsLockdownHelper.installHook();
        }

        showLoginView();
        stage.show();
        enforceFullscreen();
    }

    private void loadConfig() {
        Properties props = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/client.properties")) {
            if (in != null) {
                props.load(in);
                this.devMode = Boolean.parseBoolean(props.getProperty("devMode", "false"));
                String bl = props.getProperty("blacklist");
                if (bl != null && !bl.trim().isEmpty()) {
                    this.blacklist = List.of(bl.split(","));
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void enforceFullscreen() {
        primaryStage.setFullScreenExitHint("");
        primaryStage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH);
        primaryStage.setAlwaysOnTop(true);
        primaryStage.setResizable(false);
        var bounds = Screen.getPrimary().getBounds();
        primaryStage.setX(bounds.getMinX());
        primaryStage.setY(bounds.getMinY());
        primaryStage.setWidth(bounds.getWidth());
        primaryStage.setHeight(bounds.getHeight());
        if (!primaryStage.isFullScreen()) {
            primaryStage.setFullScreen(true);
        }
    }

    private void attachKioskKeyFilter(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            // Hidden proctor/developer exit: Ctrl+Shift+Alt+Q
            if (event.isControlDown() && event.isShiftDown() && event.isAltDown() && event.getCode() == KeyCode.Q) {
                proctorExitRequested = true;
                cleanupAll();
                Platform.exit();
                System.exit(0);
                return;
            }

            KeyCode code = event.getCode();
            boolean isMacMeta = event.isMetaDown();
            boolean isCtrl = event.isControlDown();
            boolean isAlt = event.isAltDown();

            // Block ESC, function keys (F1-F12), and OS window/fullscreen/clipboard shortcuts
            if (code == KeyCode.ESCAPE
                    || code.isFunctionKey()
                    || (isAlt && (code == KeyCode.TAB || code == KeyCode.F4 || code == KeyCode.ESCAPE || code == KeyCode.SPACE))
                    || (isCtrl && code == KeyCode.ESCAPE)
                    || isMacMeta
                    || ((isCtrl || isMacMeta) && (code == KeyCode.C || code == KeyCode.V || code == KeyCode.X || code == KeyCode.W || code == KeyCode.Q || code == KeyCode.M || code == KeyCode.H))) {
                event.consume();
            }
        });
    }

    private void showLoginView() {
        LoginView loginView = new LoginView(httpClientService, response -> {
            var webcamService = currentLoginView != null ? currentLoginView.getWebcamService() : null;
            showPreCheckView(response, webcamService);
        });

        this.currentLoginView = loginView;
        Scene loginScene = new Scene(loginView);
        attachKioskKeyFilter(loginScene);
        primaryStage.setScene(loginScene);
        enforceFullscreen();
    }

    private void showPreCheckView(QrLoginResponse response, WebcamService webcamService) {
        PreCheckView preCheckView = new PreCheckView(httpClientService, webcamService, devMode, blacklist, () -> {
            if (response.startsInSeconds() > 0) {
                showWaitingRoomView(response, webcamService);
            } else {
                showExamView(response, webcamService);
            }
        });
        Scene scene = new Scene(preCheckView);
        attachKioskKeyFilter(scene);
        primaryStage.setScene(scene);
        enforceFullscreen();
    }

    private void showWaitingRoomView(QrLoginResponse response, WebcamService webcamService) {
        WaitingRoomView waitingView = new WaitingRoomView(response, httpClientService, () -> {
            showExamView(response, webcamService);
        });
        this.currentWaitingView = waitingView;
        Scene scene = new Scene(waitingView);
        attachKioskKeyFilter(scene);
        primaryStage.setScene(scene);
        enforceFullscreen();
    }

    private void showExamView(QrLoginResponse response, WebcamService webcamService) {
        ExamView examView = new ExamView(response, httpClientService, webcamService);
        this.currentExamView = examView;
        Scene scene = new Scene(examView);
        attachKioskKeyFilter(scene);
        primaryStage.setScene(scene);
        enforceFullscreen();
    }

    private void cleanupAll() {
        WindowsLockdownHelper.uninstallHook();
        if (currentLoginView != null) {
            currentLoginView.stopCamera();
        }
        if (currentWaitingView != null) {
            currentWaitingView.cleanup();
        }
        if (currentExamView != null) {
            currentExamView.cleanup();
        }
    }

    @Override
    public void stop() throws Exception {
        cleanupAll();
        super.stop();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
