package com.clgexam.client.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class StompClient {

    private final String url;
    private final String timeTopic;
    private final String studentTopic;
    private final Consumer<String> onMessageReceived;
    private final Runnable onConnect;
    private final Runnable onDisconnect;
    private WebSocket webSocket;
    private boolean closed = false;
    private boolean reconnectScheduled = false;

    public StompClient(String url, String timeTopic, String studentTopic,
                       Consumer<String> onMessageReceived, Runnable onConnect, Runnable onDisconnect) {
        this.url = url;
        this.timeTopic = timeTopic;
        this.studentTopic = studentTopic;
        this.onMessageReceived = onMessageReceived;
        this.onConnect = onConnect;
        this.onDisconnect = onDisconnect;
    }

    public synchronized void connect() {
        if (closed) return;
        HttpClient.newHttpClient().newWebSocketBuilder()
                .buildAsync(URI.create(url), new WebSocketListener())
                .whenComplete((ws, ex) -> {
                    if (ex != null) {
                        System.err.println("WebSocket connection failed: " + ex.getMessage());
                        scheduleReconnect();
                    } else {
                        synchronized (this) {
                            this.webSocket = ws;
                            this.reconnectScheduled = false;
                        }
                    }
                });
    }

    public synchronized void disconnect() {
        closed = true;
        if (webSocket != null) {
            webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "Goodbye");
            webSocket = null;
        }
    }

    private synchronized void scheduleReconnect() {
        if (closed || reconnectScheduled) return;
        reconnectScheduled = true;
        new Thread(() -> {
            try {
                Thread.sleep(5000);
                System.out.println("Attempting to reconnect WebSocket...");
                synchronized (StompClient.this) {
                    reconnectScheduled = false;
                    if (!closed) {
                        connect();
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "ws-reconnect-thread").start();
    }

    private class WebSocketListener implements WebSocket.Listener {

        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket ws) {
            System.out.println("WebSocket opened. Sending STOMP CONNECT frame...");
            String connectFrame = "CONNECT\naccept-version:1.1,1.2\n\n\u0000";
            ws.sendText(connectFrame, true);
            ws.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                String frame = buffer.toString();
                buffer.setLength(0);
                handleStompFrame(ws, frame);
            }
            ws.request(1);
            return null;
        }

        private void handleStompFrame(WebSocket ws, String frame) {
            if (frame.startsWith("CONNECTED")) {
                System.out.println("STOMP Connected. Subscribing to topics...");
                String subTime = "SUBSCRIBE\nid:sub-0\ndestination:" + timeTopic + "\n\n\u0000";
                ws.sendText(subTime, true);

                if (studentTopic != null) {
                    String subStudent = "SUBSCRIBE\nid:sub-1\ndestination:" + studentTopic + "\n\n\u0000";
                    ws.sendText(subStudent, true);
                }

                if (onConnect != null) {
                    onConnect.run();
                }
            } else if (frame.startsWith("MESSAGE")) {
                int bodyIndex = frame.indexOf("\n\n");
                if (bodyIndex != -1) {
                    String body = frame.substring(bodyIndex + 2);
                    if (body.endsWith("\u0000")) {
                        body = body.substring(0, body.length() - 1);
                    }
                    body = body.trim();
                    if (!body.isEmpty() && onMessageReceived != null) {
                        onMessageReceived.accept(body);
                    }
                }
            } else if (frame.startsWith("ERROR")) {
                System.err.println("STOMP Server Error frame: " + frame);
            }
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
            System.out.println("WebSocket closed: " + statusCode + ", reason: " + reason);
            if (onDisconnect != null) {
                onDisconnect.run();
            }
            scheduleReconnect();
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            System.err.println("WebSocket error: " + error.getMessage());
            if (onDisconnect != null) {
                onDisconnect.run();
            }
            scheduleReconnect();
        }
    }
}
