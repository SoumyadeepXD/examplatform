package com.clgexam.client.ui;

import com.clgexam.client.service.HttpClientService;
import com.clgexam.client.service.StompClient;
import com.clgexam.common.dto.LeaderboardRow;
import com.clgexam.common.dto.QrLoginResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import java.util.List;

public class LeaderboardView extends BorderPane {

    private final QrLoginResponse session;
    private final HttpClientService httpClientService;
    private final Runnable backAction;

    private final TableView<LeaderboardRow> tableView;
    private final ObservableList<LeaderboardRow> dataList = FXCollections.observableArrayList();
    private final Label statusLabel;

    private StompClient stompClient;

    public LeaderboardView(QrLoginResponse session, HttpClientService httpClientService, Runnable backAction) {
        this.session = session;
        this.httpClientService = httpClientService;
        this.backAction = backAction;

        this.setStyle("-fx-background-color: #121212;");

        // Top Bar
        HBox topBar = new HBox(15);
        topBar.setPadding(new Insets(15, 20, 15, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setStyle("-fx-background-color: #1e1e1e; -fx-border-color: #2d2d2d; -fx-border-width: 0 0 1 0;");

        Label titleLabel = new Label("Live Exam Leaderboard (Exam ID: " + session.examId() + ")");
        titleLabel.setFont(Font.font("System", FontWeight.BOLD, 16));
        titleLabel.setTextFill(Color.web("#e0e0e0"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button backButton = new Button("Back to Problems");
        backButton.setFont(Font.font("System", FontWeight.BOLD, 13));
        backButton.setStyle("-fx-background-color: #3d3d3d; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;");
        backButton.setOnAction(e -> {
            cleanup();
            backAction.run();
        });
        backButton.setOnMouseEntered(e -> backButton.setStyle("-fx-background-color: #505050; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;"));
        backButton.setOnMouseExited(e -> backButton.setStyle("-fx-background-color: #3d3d3d; -fx-text-fill: white; -fx-background-radius: 4; -fx-cursor: hand;"));

        topBar.getChildren().addAll(titleLabel, spacer, backButton);
        this.setTop(topBar);

        // Center Content: TableView
        VBox centerPane = new VBox(15);
        centerPane.setPadding(new Insets(20));
        VBox.setVgrow(centerPane, Priority.ALWAYS);

        tableView = new TableView<>();
        tableView.setStyle(
                "-fx-background-color: #1e1e1e; " +
                "-fx-control-inner-background: #1e1e1e; " +
                "-fx-background-insets: 0; " +
                "-fx-border-color: #2d2d2d; " +
                "-fx-border-radius: 4;"
        );
        VBox.setVgrow(tableView, Priority.ALWAYS);

        // Columns
        TableColumn<LeaderboardRow, Integer> rankCol = new TableColumn<>("Rank");
        rankCol.setCellValueFactory(new PropertyValueFactory<>("rank"));
        rankCol.setPrefWidth(80);
        rankCol.setResizable(false);
        rankCol.setStyle("-fx-alignment: CENTER;");

        TableColumn<LeaderboardRow, String> nameCol = new TableColumn<>("Student Name");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("studentName"));
        nameCol.setPrefWidth(300);

        TableColumn<LeaderboardRow, Integer> scoreCol = new TableColumn<>("Total Score");
        scoreCol.setCellValueFactory(new PropertyValueFactory<>("totalScore"));
        scoreCol.setPrefWidth(120);
        scoreCol.setStyle("-fx-alignment: CENTER;");

        TableColumn<LeaderboardRow, Integer> solvedCol = new TableColumn<>("Problems Solved");
        solvedCol.setCellValueFactory(new PropertyValueFactory<>("problemsSolved"));
        solvedCol.setPrefWidth(150);
        solvedCol.setStyle("-fx-alignment: CENTER;");

        TableColumn<LeaderboardRow, String> timeCol = new TableColumn<>("Last Submission Time");
        timeCol.setCellValueFactory(new PropertyValueFactory<>("lastSubmissionAt"));
        timeCol.setPrefWidth(220);

        tableView.getColumns().addAll(List.of(rankCol, nameCol, scoreCol, solvedCol, timeCol));
        tableView.setItems(dataList);

        // Highlighting logic: logged-in student row
        final Long loggedInStudentId = session.studentId();
        tableView.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(LeaderboardRow item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setStyle("");
                } else if (item.studentId().equals(loggedInStudentId)) {
                    // Modern emerald green tint highlight with bold font
                    setStyle("-fx-background-color: #1b3d2f; -fx-font-weight: bold;");
                } else {
                    setStyle("");
                }
            }
        });

        statusLabel = new Label("Loading standings...");
        statusLabel.setFont(Font.font("System", FontWeight.NORMAL, 13));
        statusLabel.setTextFill(Color.web("#888888"));

        centerPane.getChildren().addAll(tableView, statusLabel);
        this.setCenter(centerPane);

        // Initialize Data & STOMP subscription
        loadLeaderboardData();
        setupWebSocket();
    }

    private void loadLeaderboardData() {
        new Thread(() -> {
            try {
                List<LeaderboardRow> standings = httpClientService.fetchLeaderboard(session.examId());
                Platform.runLater(() -> {
                    dataList.setAll(standings);
                    statusLabel.setText("Real-time leaderboard active. Standings sync automatically.");
                    statusLabel.setTextFill(Color.web("#888888"));
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    statusLabel.setText("Failed to load initial leaderboard: " + ex.getMessage());
                    statusLabel.setTextFill(Color.web("#cf6679"));
                });
            }
        }).start();
    }

    private void setupWebSocket() {
        String wsUrl = "ws://localhost:8080/ws/exam/" + session.examId();
        String leaderboardTopic = "/topic/exam/" + session.examId() + "/leaderboard";
        ObjectMapper mapper = new ObjectMapper();

        stompClient = new StompClient(
                wsUrl,
                leaderboardTopic,
                null,
                payload -> {
                    try {
                        List<LeaderboardRow> standings = mapper.readValue(
                                payload,
                                new TypeReference<List<LeaderboardRow>>() {}
                        );
                        Platform.runLater(() -> dataList.setAll(standings));
                    } catch (Exception e) {
                        System.err.println("Failed to parse leaderboard websocket update: " + e.getMessage());
                    }
                },
                () -> System.out.println("Leaderboard STOMP sync connected."),
                () -> System.out.println("Leaderboard STOMP disconnected.")
        );
        stompClient.connect();
    }

    public void cleanup() {
        if (stompClient != null) {
            stompClient.disconnect();
            stompClient = null;
        }
    }
}
