package com.clgexam.client.ui;

import com.clgexam.client.service.HttpClientService;
import com.clgexam.common.dto.QrLoginResponse;
import com.clgexam.common.dto.TimeSyncResponse;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;
import javafx.util.Duration;

public class WaitingRoomView extends VBox {

    private final QrLoginResponse session;
    private final HttpClientService httpClientService;
    private final Runnable onExamStarted;

    private final Label countdownLabel = new Label("--:--:--");
    private final Label statusLabel = new Label("Synchronizing with exam server...");

    private long startsInSeconds;
    private Timeline tickTimeline;
    private Timeline syncTimeline;
    private boolean transitioned = false;

    public WaitingRoomView(QrLoginResponse session, HttpClientService httpClientService, Runnable onExamStarted) {
        this.session = session;
        this.httpClientService = httpClientService;
        this.onExamStarted = onExamStarted;
        this.startsInSeconds = Math.max(0, session.startsInSeconds());

        this.setStyle("-fx-background-color: " + Theme.bgPrimaryHex() + ";");
        this.setAlignment(Pos.CENTER);
        this.setPadding(new Insets(40));

        VBox card = new VBox(18);
        card.setMaxWidth(560);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(36));
        card.setStyle("-fx-background-color: " + Theme.bgSecondaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 6; -fx-background-radius: 6;");

        Label badge = new Label("PRE-EXAM WAITING ROOM");
        badge.setFont(Theme.font(12, FontWeight.BOLD));
        badge.setTextFill(Theme.textSecondary());

        String examTitle = (session.examTitle() != null && !session.examTitle().isBlank())
                ? session.examTitle()
                : "Exam #" + session.examId();
        Label titleLabel = new Label(examTitle);
        titleLabel.setFont(Theme.font(20, FontWeight.BOLD));
        titleLabel.setTextFill(Theme.textPrimary());
        titleLabel.setWrapText(true);

        Label infoLabel = new Label("Questions are locked until the official start time.\nDo not exit fullscreen or disconnect devices.");
        infoLabel.setFont(Theme.font(12, FontWeight.NORMAL));
        infoLabel.setTextFill(Theme.textSecondary());
        infoLabel.setWrapText(true);

        Label startsInCaption = new Label("EXAM STARTS IN");
        startsInCaption.setFont(Theme.font(11, FontWeight.BOLD));
        startsInCaption.setTextFill(Theme.textSecondary());

        countdownLabel.setFont(Theme.font(42, FontWeight.BOLD));
        countdownLabel.setTextFill(Theme.accent());

        statusLabel.setFont(Theme.font(12, FontWeight.NORMAL));
        statusLabel.setTextFill(Theme.textSecondary());

        card.getChildren().addAll(badge, titleLabel, infoLabel, startsInCaption, countdownLabel, statusLabel);
        this.getChildren().add(card);

        updateCountdownText();
        startTimers();
    }

    private void updateCountdownText() {
        long h = startsInSeconds / 3600;
        long m = (startsInSeconds % 3600) / 60;
        long s = startsInSeconds % 60;
        countdownLabel.setText(String.format("%02d:%02d:%02d", h, m, s));
    }

    private void startTimers() {
        tickTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (startsInSeconds > 0) {
                startsInSeconds--;
                updateCountdownText();
            }
            if (startsInSeconds <= 0) {
                syncWithServer();
            }
        }));
        tickTimeline.setCycleCount(Timeline.INDEFINITE);
        tickTimeline.play();

        syncTimeline = new Timeline(new KeyFrame(Duration.seconds(5), e -> syncWithServer()));
        syncTimeline.setCycleCount(Timeline.INDEFINITE);
        syncTimeline.play();

        syncWithServer();
    }

    private void syncWithServer() {
        new Thread(() -> {
            try {
                httpClientService.sendHeartbeat(session.sessionId());
                TimeSyncResponse sync = httpClientService.fetchTimeRemaining(session.examId());
                Platform.runLater(() -> {
                    if (sync.started() || sync.startsInSeconds() <= 0) {
                        enterExam();
                    } else {
                        startsInSeconds = sync.startsInSeconds();
                        updateCountdownText();
                        statusLabel.setText("Connected • Server clock synchronized");
                        statusLabel.setTextFill(Theme.success());
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    statusLabel.setText("Waiting for server sync...");
                    statusLabel.setTextFill(Theme.warning());
                });
            }
        }, "waiting-room-sync").start();
    }

    private void enterExam() {
        if (transitioned) return;
        transitioned = true;
        cleanup();
        onExamStarted.run();
    }

    public void cleanup() {
        if (tickTimeline != null) tickTimeline.stop();
        if (syncTimeline != null) syncTimeline.stop();
    }
}
