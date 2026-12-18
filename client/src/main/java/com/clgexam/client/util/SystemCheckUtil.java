package com.clgexam.client.util;

import javafx.stage.Screen;
import javax.swing.filechooser.FileSystemView;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class SystemCheckUtil {

    private static final Set<String> MAC_SYSTEM_VOLUMES = Set.of(
            "Macintosh HD", "Preboot", "Recovery", "VM", "Update", "Data", "com.apple.TimeMachine.localsnapshots"
    );

    private SystemCheckUtil() {
    }

    public static int getScreenCount() {
        return Screen.getScreens().size();
    }

    public static List<String> detectExternalStorage() {
        List<String> detected = new ArrayList<>();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

        if (os.contains("mac")) {
            File volumesDir = new File("/Volumes");
            File[] volumes = volumesDir.listFiles();
            if (volumes != null) {
                for (File vol : volumes) {
                    String name = vol.getName();
                    if (name.startsWith(".") || MAC_SYSTEM_VOLUMES.contains(name)) {
                        continue;
                    }
                    try {
                        Path real = vol.toPath().toRealPath();
                        if ("/".equals(real.toString())) {
                            continue; // Symlink to root Macintosh HD
                        }
                    } catch (Exception ignored) {
                    }
                    detected.add(name);
                }
            }
        } else if (os.contains("win")) {
            FileSystemView fsv = FileSystemView.getFileSystemView();
            File[] roots = File.listRoots();
            if (roots != null) {
                for (File root : roots) {
                    try {
                        String desc = fsv.getSystemTypeDescription(root);
                        if (desc != null) {
                            String lower = desc.toLowerCase(Locale.ROOT);
                            if (lower.contains("removable") || lower.contains("usb") || lower.contains("cd")) {
                                detected.add(root.getAbsolutePath() + " (" + desc + ")");
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        } else {
            // Linux: /media/<user>/*, /run/media/<user>/*, /mnt/*
            for (String base : List.of("/media", "/run/media", "/mnt")) {
                File dir = new File(base);
                if (dir.exists() && dir.isDirectory()) {
                    File[] children = dir.listFiles();
                    if (children != null) {
                        for (File child : children) {
                            if (child.isDirectory() && !child.getName().startsWith(".")) {
                                if (base.equals("/mnt")) {
                                    detected.add(child.getAbsolutePath());
                                } else {
                                    File[] sub = child.listFiles();
                                    if (sub != null) {
                                        for (File mount : sub) {
                                            if (Files.isDirectory(mount.toPath())) {
                                                detected.add(mount.getAbsolutePath());
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return detected;
    }

    public static List<String> findBlacklistedProcesses(List<String> blacklist) {
        List<String> found = new ArrayList<>();
        if (blacklist == null || blacklist.isEmpty()) {
            return found;
        }
        ProcessHandle.allProcesses().forEach(ph -> {
            String cmd = ph.info().command().orElse("");
            String lowerCmd = cmd.toLowerCase(Locale.ROOT);
            for (String bl : blacklist) {
                String trimmed = bl.trim().toLowerCase(Locale.ROOT);
                if (!trimmed.isEmpty() && lowerCmd.contains(trimmed) && !found.contains(trimmed)) {
                    found.add(trimmed);
                }
            }
        });
        return found;
    }
}
