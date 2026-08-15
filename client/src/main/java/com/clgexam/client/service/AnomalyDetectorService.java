package com.clgexam.client.service;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;
import org.opencv.videoio.VideoWriter;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

import java.util.*;
import java.util.concurrent.*;

public class AnomalyDetectorService {

    static {
        try {
            nu.pattern.OpenCV.loadLocally();
            System.out.println("OpenCV native library initialized.");
        } catch (Throwable t) {
            System.err.println("OpenCV load error: " + t.getMessage());
        }
    }

    public record PendingClip(Long violationId, File clipFile, String type, int durationSeconds) {}

    private final HttpClientService httpClientService;
    private final Long sessionId;
    private CascadeClassifier faceCascade;
    private boolean initialized = false;

    private final Queue<BufferedImage> rollingBuffer = new ConcurrentLinkedQueue<>();
    private static final int ROLLING_BUFFER_MAX_SIZE = 40; // ~20 seconds at 2 FPS

    private final List<PendingClip> pendingClips = Collections.synchronizedList(new ArrayList<>());
    private final Map<String, Long> lastTriggerTimeMap = new ConcurrentHashMap<>();

    private int consecutiveNoFaceTicks = 0;
    private int consecutiveMultiFaceTicks = 0;
    private int consecutiveLookingAwayTicks = 0;

    private long lastAnalysisTimeMs = 0;
    private static final long ANALYSIS_INTERVAL_MS = 500; // 2 FPS

    public AnomalyDetectorService(HttpClientService httpClientService, Long sessionId) {
        this.httpClientService = httpClientService;
        this.sessionId = sessionId;
        initCascade();
    }

    private void initCascade() {
        try {
            File tempXml = File.createTempFile("haarcascade_frontalface_", ".xml");
            tempXml.deleteOnExit();

            InputStream in = getClass().getResourceAsStream("/haarcascade_frontalface_alt.xml");
            if (in == null) {
                in = getClass().getResourceAsStream("/haarcascade_frontalface_default.xml");
            }

            if (in != null) {
                try (FileOutputStream out = new FileOutputStream(tempXml)) {
                    in.transferTo(out);
                }
                this.faceCascade = new CascadeClassifier(tempXml.getAbsolutePath());
                if (!faceCascade.empty()) {
                    initialized = true;
                    System.out.println("OpenCV Haar cascade classifier loaded.");
                } else {
                    System.err.println("Cascade classifier was empty.");
                }
            } else {
                System.err.println("Haar cascade XML resource missing.");
            }
        } catch (Exception e) {
            System.err.println("Failed to initialize Haar cascade: " + e.getMessage());
        }
    }

    public void processFrame(BufferedImage frame) {
        if (frame == null) return;

        // Maintain rolling buffer (~20 seconds of lead-up context)
        rollingBuffer.add(deepCopyImage(frame));
        while (rollingBuffer.size() > ROLLING_BUFFER_MAX_SIZE) {
            rollingBuffer.poll();
        }

        long now = System.currentTimeMillis();
        if (now - lastAnalysisTimeMs < ANALYSIS_INTERVAL_MS) {
            return;
        }
        lastAnalysisTimeMs = now;

        if (!initialized || faceCascade == null || faceCascade.empty()) {
            return;
        }

        new Thread(() -> analyzeFrame(frame), "anomaly-analysis-thread").start();
    }

    private void analyzeFrame(BufferedImage image) {
        Mat mat = null;
        Mat gray = null;
        try {
            mat = bufferedImageToMat(image);
            gray = new Mat();
            Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY);
            Imgproc.equalizeHist(gray, gray);

            MatOfRect faces = new MatOfRect();
            faceCascade.detectMultiScale(
                    gray,
                    faces,
                    1.1,
                    3,
                    0,
                    new Size(30, 30),
                    new Size()
            );

            Rect[] facesArray = faces.toArray();
            int count = facesArray.length;

            // Check 1: Face Presence (Zero faces for >= 10s or >=2 faces for >= 2s)
            if (count == 0) {
                consecutiveNoFaceTicks++;
                consecutiveMultiFaceTicks = 0;
                consecutiveLookingAwayTicks = 0;

                if (consecutiveNoFaceTicks >= 20) { // 20 ticks * 0.5s = 10s
                    triggerAnomaly("ANOMALY_NO_FACE", "No face detected in frame for 10+ seconds.");
                    consecutiveNoFaceTicks = 0;
                }
            } else if (count >= 2) {
                consecutiveMultiFaceTicks++;
                consecutiveNoFaceTicks = 0;
                consecutiveLookingAwayTicks = 0;

                if (consecutiveMultiFaceTicks >= 4) { // 4 ticks * 0.5s = 2s
                    triggerAnomaly("ANOMALY_MULTIPLE_FACES", "Multiple faces (" + count + ") detected in frame.");
                    consecutiveMultiFaceTicks = 0;
                }
            } else { // Exactly 1 face
                consecutiveNoFaceTicks = 0;
                consecutiveMultiFaceTicks = 0;

                // Check 2: Head Orientation / Gaze (looking away for >= 5s)
                Rect face = facesArray[0];
                double faceCenterX = face.x + (face.width / 2.0);
                double frameCenterX = mat.width() / 2.0;
                double horizontalOffsetRatio = Math.abs(faceCenterX - frameCenterX) / (double) mat.width();
                double aspect = (double) face.width / (double) face.height;

                if (horizontalOffsetRatio > 0.25 || aspect > 1.35 || aspect < 0.60) {
                    consecutiveLookingAwayTicks++;
                    if (consecutiveLookingAwayTicks >= 10) { // 10 ticks * 0.5s = 5s
                        triggerAnomaly("ANOMALY_LOOKING_AWAY", "Student face turned away from screen for 5+ seconds.");
                        consecutiveLookingAwayTicks = 0;
                    }
                } else {
                    consecutiveLookingAwayTicks = 0;
                }
            }
        } catch (Exception e) {
            // Ignore frame processing errors
        } finally {
            if (mat != null) mat.release();
            if (gray != null) gray.release();
        }
    }

    private void triggerAnomaly(String type, String detail) {
        long now = System.currentTimeMillis();
        Long lastTrigger = lastTriggerTimeMap.get(type);
        if (lastTrigger != null && (now - lastTrigger < 30000)) {
            // Cooldown 30s per anomaly type to prevent clip flooding
            return;
        }
        lastTriggerTimeMap.put(type, now);

        System.out.println("ANOMALY TRIGGERED: " + type + " - " + detail);

        // Snapshot lead-up frames from rolling buffer
        List<BufferedImage> clipFrames = new ArrayList<>(rollingBuffer);

        new Thread(() -> {
            try {
                // 1. Fire lightweight REST metadata POST immediately
                Long violationId = httpClientService.reportViolation(sessionId, type, detail);
                if (violationId == null) {
                    violationId = System.currentTimeMillis();
                }

                // 2. Wait ~10s to collect post-trigger follow-up frames
                Thread.sleep(10000);
                clipFrames.addAll(new ArrayList<>(rollingBuffer));

                // 3. Save clip locally
                File clipFile = writeClipToFile(clipFrames, violationId, type);
                if (clipFile != null && clipFile.exists()) {
                    int durationSecs = Math.max(1, clipFrames.size() / 2);
                    pendingClips.add(new PendingClip(violationId, clipFile, type, durationSecs));
                    System.out.println("Saved local anomaly clip: " + clipFile.getAbsolutePath() + " for violationId: " + violationId);
                }
            } catch (Exception ex) {
                System.err.println("Error saving local anomaly clip: " + ex.getMessage());
            }
        }, "clip-recorder-thread").start();
    }

    private File writeClipToFile(List<BufferedImage> frames, Long violationId, String type) {
        if (frames.isEmpty()) return null;
        try {
            File tempDir = new File(System.getProperty("java.io.tmpdir"), "aegis-clips");
            if (!tempDir.exists()) tempDir.mkdirs();

            File clipFile = new File(tempDir, "clip_" + type + "_" + violationId + "_" + System.currentTimeMillis() + ".avi");
            int width = frames.get(0).getWidth();
            int height = frames.get(0).getHeight();

            Size frameSize = new Size(width, height);
            VideoWriter writer = new VideoWriter(
                    clipFile.getAbsolutePath(),
                    VideoWriter.fourcc('M', 'J', 'P', 'G'),
                    2.0, // 2 FPS
                    frameSize,
                    true
            );

            if (!writer.isOpened()) {
                System.err.println("VideoWriter failed to open, fallback to image sequence");
                writer.release();
                return null;
            }

            for (BufferedImage img : frames) {
                Mat m = bufferedImageToMat(img);
                writer.write(m);
                m.release();
            }

            writer.release();
            return clipFile;
        } catch (Exception ex) {
            System.err.println("Failed to write clip video: " + ex.getMessage());
            return null;
        }
    }

    public void uploadAllPendingClips() {
        if (pendingClips.isEmpty()) {
            System.out.println("No pending anomaly clips to upload.");
            return;
        }

        System.out.println("Uploading " + pendingClips.size() + " pending anomaly video clip(s) to server...");
        List<PendingClip> copyList = new ArrayList<>(pendingClips);

        for (PendingClip clip : copyList) {
            boolean success = false;
            for (int attempt = 1; attempt <= 2; attempt++) {
                try {
                    httpClientService.uploadViolationFootage(clip.violationId(), clip.clipFile(), clip.durationSeconds());
                    success = true;
                    System.out.println("Successfully uploaded clip for violationId: " + clip.violationId());
                    break;
                } catch (Exception ex) {
                    System.err.println("Upload attempt " + attempt + " failed for clip " + clip.clipFile().getName() + ": " + ex.getMessage());
                }
            }

            // CRITICAL REQUIREMENT: Delete local file after upload attempt
            if (clip.clipFile().exists()) {
                boolean deleted = clip.clipFile().delete();
                System.out.println("Deleted local clip file: " + clip.clipFile().getName() + " (success=" + deleted + ")");
            }
            pendingClips.remove(clip);
        }
    }

    private Mat bufferedImageToMat(BufferedImage image) {
        BufferedImage converted = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D g = converted.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();

        byte[] pixels = ((DataBufferByte) converted.getRaster().getDataBuffer()).getData();
        Mat mat = new Mat(converted.getHeight(), converted.getWidth(), CvType.CV_8UC3);
        mat.put(0, 0, pixels);
        return mat;
    }

    private BufferedImage deepCopyImage(BufferedImage bi) {
        BufferedImage cm = new BufferedImage(bi.getWidth(), bi.getHeight(), bi.getType() != 0 ? bi.getType() : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = cm.createGraphics();
        g.drawImage(bi, 0, 0, null);
        g.dispose();
        return cm;
    }
}
