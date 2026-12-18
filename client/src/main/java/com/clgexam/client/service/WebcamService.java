package com.clgexam.client.service;

import com.github.sarxos.webcam.Webcam;
import com.github.sarxos.webcam.WebcamResolution;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import java.awt.image.BufferedImage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class WebcamService {

    public interface FrameCallback {
        void onFrameReceived(Image image);
    }

    public interface QrCallback {
        void onQrDecoded(String qrText);
    }

    public interface RawFrameCallback {
        void onRawFrameReceived(BufferedImage bufferedImage);
    }

    private Webcam webcam;
    private ScheduledExecutorService executor;
    private FrameCallback frameCallback;
    private QrCallback qrCallback;
    private RawFrameCallback rawFrameCallback;
    private boolean active = false;

    public WebcamService(FrameCallback frameCallback, QrCallback qrCallback) {
        this.frameCallback = frameCallback;
        this.qrCallback = qrCallback;
    }

    public synchronized void setFrameCallback(FrameCallback frameCallback) {
        this.frameCallback = frameCallback;
    }

    public synchronized void setQrCallback(QrCallback qrCallback) {
        this.qrCallback = qrCallback;
    }

    public synchronized void setRawFrameCallback(RawFrameCallback rawFrameCallback) {
        this.rawFrameCallback = rawFrameCallback;
    }

    public synchronized boolean isCameraReady() {
        try {
            if (webcam != null && webcam.isOpen()) {
                return true;
            }
            return Webcam.getDefault() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public synchronized boolean isRunning() {
        return active && webcam != null && webcam.isOpen();
    }

    public synchronized boolean start() {
        if (active) return true;
        try {
            webcam = Webcam.getDefault();
            if (webcam == null) {
                return false;
            }
            webcam.setViewSize(WebcamResolution.QVGA.getSize());
            if (!webcam.open()) {
                return false;
            }
            active = true;
            executor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "webcam-capture-thread");
                t.setDaemon(true);
                return t;
            });
            executor.scheduleAtFixedRate(this::captureFrame, 0, 150, TimeUnit.MILLISECONDS);
            return true;
        } catch (Exception ex) {
            if (webcam != null && webcam.isOpen()) {
                webcam.close();
            }
            return false;
        }
    }

    public synchronized void stop() {
        active = false;
        if (executor != null) {
            executor.shutdown();
            try {
                executor.awaitTermination(1, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            executor = null;
        }
        if (webcam != null) {
            try {
                if (webcam.isOpen()) {
                    webcam.close();
                }
            } catch (Exception ignored) {
            }
            webcam = null;
        }
    }

    private void captureFrame() {
        if (!active || webcam == null || !webcam.isOpen()) return;

        try {
            BufferedImage image = webcam.getImage();
            if (image == null) return;

            if (qrCallback != null) {
                String qrResult = decodeQr(image);
                if (qrResult != null) {
                    QrCallback cb = qrCallback;
                    qrCallback = null;
                    Platform.runLater(() -> cb.onQrDecoded(qrResult));
                }
            }

            if (frameCallback != null) {
                WritableImage fxImage = convertToFxImage(image);
                if (fxImage != null) {
                    Platform.runLater(() -> frameCallback.onFrameReceived(fxImage));
                }
            }

            if (rawFrameCallback != null) {
                rawFrameCallback.onRawFrameReceived(image);
            }
        } catch (Exception ignored) {
        }
    }

    private String decodeQr(BufferedImage image) {
        try {
            LuminanceSource source = new BufferedImageLuminanceSource(image);
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
            Result result = new MultiFormatReader().decode(bitmap);
            return result.getText();
        } catch (Exception e) {
            return null;
        }
    }

    private WritableImage convertToFxImage(BufferedImage img) {
        int width = img.getWidth();
        int height = img.getHeight();
        WritableImage wr = new WritableImage(width, height);
        PixelWriter pw = wr.getPixelWriter();
        int[] rgb = img.getRGB(0, 0, width, height, null, 0, width);
        pw.setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), rgb, 0, width);
        return wr;
    }
}
