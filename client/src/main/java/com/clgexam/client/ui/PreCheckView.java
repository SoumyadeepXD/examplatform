package com.clgexam.client.ui;

import com.clgexam.client.service.HttpClientService;
import com.clgexam.client.service.WebcamService;
import com.clgexam.client.util.SystemCheckUtil;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.FontWeight;

import java.util.List;

public class PreCheckView extends VBox {

    private final HttpClientService httpClientService;
    private final WebcamService webcamService;
    private final boolean devMode;
    private final List<String> blacklist;
    private final Runnable onAllPassed;

    private final Label displayStatus = new Label("Checking...");
    private final Label storageStatus = new Label("Checking...");
    private final Label processStatus = new Label("Checking...");
    private final Label serverStatus = new Label("Checking...");
    private final Label webcamStatus = new Label("Checking...");
    private final Label summaryLabel = new Label("Running pre-exam security & hardware verification...");
    private final Button proceedBtn = new Button("Proceed to Exam");
    private final Button recheckBtn = new Button("Re-run Checks");

    public PreCheckView(
            HttpClientService httpClientService,
            WebcamService webcamService,
            boolean devMode,
            List<String> blacklist,
            Runnable onAllPassed
    ) {
        this.httpClientService = httpClientService;
        this.webcamService = webcamService;
        this.devMode = devMode;
        this.blacklist = blacklist;
        this.onAllPassed = onAllPassed;

        this.setStyle("-fx-background-color: " + Theme.bgPrimaryHex() + ";");
        this.setAlignment(Pos.CENTER);
        this.setPadding(new Insets(40));
        this.setSpacing(20);

        VBox card = new VBox(16);
        card.setMaxWidth(640);
        card.setPadding(new Insets(28));
        card.setStyle("-fx-background-color: " + Theme.bgSecondaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 6; -fx-background-radius: 6;");

        Label title = new Label("SYSTEM & SECURITY PRE-CHECK");
        title.setFont(Theme.font(18, FontWeight.BOLD));
        title.setTextFill(Theme.accent());

        Label subtitle = new Label("All hardware and lockdown checks must pass before entering the exam.");
        subtitle.setFont(Theme.font(12, FontWeight.NORMAL));
        subtitle.setTextFill(Theme.textSecondary());
        subtitle.setWrapText(true);

        VBox checksBox = new VBox(10);
        checksBox.setPadding(new Insets(10, 0, 10, 0));
        checksBox.getChildren().addAll(
                buildRow("1. Single Display Only", displayStatus),
                buildRow("2. External Storage / USB Drives", storageStatus),
                buildRow("3. Unauthorized Background Apps", processStatus),
                buildRow("4. Local Exam Server Connection", serverStatus),
                buildRow("5. Webcam / Proctoring Camera", webcamStatus)
        );

        summaryLabel.setFont(Theme.font(12, FontWeight.BOLD));
        summaryLabel.setTextFill(Theme.textSecondary());
        summaryLabel.setWrapText(true);

        recheckBtn.setFont(Theme.font(12, FontWeight.BOLD));
        recheckBtn.setPadding(new Insets(8, 16, 8, 16));
        recheckBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: " + Theme.textPrimaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 4; -fx-cursor: hand;");
        recheckBtn.setOnAction(e -> runChecks());

        proceedBtn.setFont(Theme.font(13, FontWeight.BOLD));
        proceedBtn.setPadding(new Insets(8, 20, 8, 20));
        proceedBtn.setDisable(true);
        proceedBtn.setStyle("-fx-background-color: " + Theme.accentHex() + "; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
        proceedBtn.setOnAction(e -> onAllPassed.run());

        HBox actions = new HBox(12, recheckBtn, proceedBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        card.getChildren().addAll(title, subtitle, checksBox, summaryLabel, actions);
        this.getChildren().add(card);

        runChecks();
    }

    private HBox buildRow(String name, Label statusLabel) {
        HBox row = new HBox(12);
        row.setPadding(new Insets(10, 12, 10, 12));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-background-color: " + Theme.bgPrimaryHex() + "; -fx-border-color: " + Theme.borderColorHex() + "; -fx-border-radius: 4; -fx-background-radius: 4;");

        Label nameLabel = new Label(name);
        nameLabel.setFont(Theme.font(12, FontWeight.BOLD));
        nameLabel.setTextFill(Theme.textPrimary());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        statusLabel.setFont(Theme.font(12, FontWeight.BOLD));
        statusLabel.setTextFill(Theme.textSecondary());

        row.getChildren().addAll(nameLabel, spacer, statusLabel);
        return row;
    }

    public void runChecks() {
        proceedBtn.setDisable(true);
        recheckBtn.setDisable(true);
        summaryLabel.setText("Running checks...");
        summaryLabel.setTextFill(Theme.textSecondary());

        new Thread(() -> {
            int screens = SystemCheckUtil.getScreenCount();
            boolean displayOk = screens == 1;

            List<String> external = SystemCheckUtil.detectExternalStorage();
            boolean storageOk = external.isEmpty();

            List<String> procs = SystemCheckUtil.findBlacklistedProcesses(blacklist);
            boolean procsOk = procs.isEmpty();

            boolean serverOk = httpClientService.checkServerStatus();

            boolean camOk = webcamService != null && webcamService.isCameraReady();
            boolean isMacArm64 = System.getProperty("os.name", "").toLowerCase().contains("mac")
                    && System.getProperty("os.arch", "").toLowerCase().contains("aarch64");
            boolean camPass = camOk || devMode || isMacArm64;

            boolean allOk = displayOk && storageOk && procsOk && serverOk && camPass;

            Platform.runLater(() -> {
                setStatus(displayStatus, displayOk,
                        displayOk ? "PASS (1 Display)" : "FAIL (" + screens + " Displays)");
                setStatus(storageStatus, storageOk,
                        storageOk ? "PASS (None)" : "FAIL (" + String.join(", ", external) + ")");
                setStatus(processStatus, procsOk,
                        procsOk ? "PASS (Clean)" : "FAIL (" + String.join(", ", procs) + ")");
                setStatus(serverStatus, serverOk,
                        serverOk ? "PASS (Connected)" : "FAIL (Unreachable)");

                if (camOk) {
                    setStatus(webcamStatus, true, "PASS (Ready)");
                } else if (devMode || isMacArm64) {
                    webcamStatus.setText(isMacArm64 ? "WARN (macOS arm64)" : "WARN (devMode bypass)");
                    webcamStatus.setTextFill(Theme.warning());
                } else {
                    setStatus(webcamStatus, false, "FAIL (No Camera)");
                }

                if (allOk) {
                    summaryLabel.setText("All pre-checks passed. You may proceed.");
                    summaryLabel.setTextFill(Theme.success());
                    proceedBtn.setDisable(false);
                } else {
                    summaryLabel.setText("Resolve all FAIL items above (disconnect extra monitors/USB drives, close blocked apps) and click Re-run Checks.");
                    summaryLabel.setTextFill(Theme.danger());
                    proceedBtn.setDisable(true);
                }
                recheckBtn.setDisable(false);
            });
        }, "pre-check-runner").start();
    }

    private void setStatus(Label label, boolean ok, String text) {
        label.setText(text);
        label.setTextFill(ok ? Theme.success() : Theme.danger());
    }
}
