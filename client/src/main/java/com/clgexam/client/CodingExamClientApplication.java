package com.clgexam.client;

import com.clgexam.client.service.HttpClientService;
import com.clgexam.client.ui.ExamView;
import com.clgexam.client.ui.LoginView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class CodingExamClientApplication extends Application {

    private HttpClientService httpClientService;
    private Stage primaryStage;
    private LoginView currentLoginView;
    private ExamView currentExamView;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        this.httpClientService = new HttpClientService();

        boolean devMode = loadDevModeConfig();
        if (!devMode) {
            stage.initStyle(javafx.stage.StageStyle.UNDECORATED);
        }

        showLoginView();

        stage.setTitle("Secure Coding Exam Client");
        
        // Clean camera release if window is closed
        stage.setOnCloseRequest(e -> {
            if (currentLoginView != null) {
                currentLoginView.stopCamera();
            }
            if (currentExamView != null) {
                currentExamView.cleanup();
            }
        });

        stage.show();
    }

    private boolean loadDevModeConfig() {
        java.util.Properties props = new java.util.Properties();
        try (java.io.InputStream in = getClass().getResourceAsStream("/client.properties")) {
            if (in != null) {
                props.load(in);
                return Boolean.parseBoolean(props.getProperty("devMode", "true"));
            }
        } catch (Exception e) {
            // ignore
        }
        return true;
    }

    private void showLoginView() {
        LoginView loginView = new LoginView(httpClientService, response -> {
            // Clean close camera upon success transition
            if (currentLoginView != null) {
                currentLoginView.stopCamera();
            }
            ExamView examView = new ExamView(response, httpClientService);
            this.currentExamView = examView;
            Scene examScene = new Scene(examView, 1100, 700);
            primaryStage.setScene(examScene);
            primaryStage.centerOnScreen();
        });

        this.currentLoginView = loginView;
        Scene loginScene = new Scene(loginView, 640, 520); // slightly taller to fit webcam preview nicely
        primaryStage.setScene(loginScene);
    }

    @Override
    public void stop() throws Exception {
        if (currentLoginView != null) {
            currentLoginView.stopCamera();
        }
        if (currentExamView != null) {
            currentExamView.cleanup();
        }
        super.stop();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
