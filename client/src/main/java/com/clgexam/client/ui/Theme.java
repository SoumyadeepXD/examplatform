package com.clgexam.client.ui;

import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.io.InputStream;

public class Theme {

    public enum Mode {
        DARK, LIGHT
    }

    private static Mode currentMode = Mode.DARK;

    private static Font monoRegular;
    private static Font monoBold;
    private static String fontFamilyName = "JetBrains Mono";

    public static void init() {
        try {
            InputStream regStream = Theme.class.getResourceAsStream("/fonts/JetBrainsMono-Regular.ttf");
            if (regStream != null) {
                monoRegular = Font.loadFont(regStream, 13);
                if (monoRegular != null) {
                    fontFamilyName = monoRegular.getFamily();
                }
            }
            InputStream boldStream = Theme.class.getResourceAsStream("/fonts/JetBrainsMono-Bold.ttf");
            if (boldStream != null) {
                monoBold = Font.loadFont(boldStream, 13);
            }
        } catch (Exception e) {
            System.err.println("Failed to load bundled font: " + e.getMessage());
        }
    }

    public static Mode getMode() {
        return currentMode;
    }

    public static void setMode(Mode mode) {
        currentMode = mode;
    }

    public static boolean isDark() {
        return currentMode == Mode.DARK;
    }

    public static Font font(double size) {
        return font(size, FontWeight.NORMAL);
    }

    public static Font font(double size, FontWeight weight) {
        try {
            if (weight == FontWeight.BOLD || weight == FontWeight.EXTRA_BOLD || weight == FontWeight.SEMI_BOLD) {
                InputStream is = Theme.class.getResourceAsStream("/fonts/JetBrainsMono-Bold.ttf");
                if (is != null) {
                    Font f = Font.loadFont(is, size);
                    if (f != null) return f;
                }
            } else {
                InputStream is = Theme.class.getResourceAsStream("/fonts/JetBrainsMono-Regular.ttf");
                if (is != null) {
                    Font f = Font.loadFont(is, size);
                    if (f != null) return f;
                }
            }
        } catch (Exception e) {
            // Ignore
        }
        return Font.font("Monospaced", weight, size);
    }

    // Color definitions
    public static Color bgPrimary() {
        return isDark() ? Color.web("#0d1117") : Color.web("#ffffff");
    }

    public static Color bgSecondary() {
        return isDark() ? Color.web("#161b22") : Color.web("#f6f8fa");
    }

    public static Color borderColor() {
        return isDark() ? Color.web("#30363d") : Color.web("#d0d7de");
    }

    public static Color textPrimary() {
        return isDark() ? Color.web("#e6edf3") : Color.web("#1f2328");
    }

    public static Color textSecondary() {
        return isDark() ? Color.web("#8d96a0") : Color.web("#656d76");
    }

    public static Color accent() {
        return isDark() ? Color.web("#4493f8") : Color.web("#0969da");
    }

    public static Color success() {
        return isDark() ? Color.web("#3fb950") : Color.web("#1a7f37");
    }

    public static Color warning() {
        return isDark() ? Color.web("#d29922") : Color.web("#9a6700");
    }

    public static Color danger() {
        return isDark() ? Color.web("#f85149") : Color.web("#cf222e");
    }

    // Hex String representations for CSS
    public static String bgPrimaryHex() {
        return isDark() ? "#0d1117" : "#ffffff";
    }

    public static String bgSecondaryHex() {
        return isDark() ? "#161b22" : "#f6f8fa";
    }

    public static String borderColorHex() {
        return isDark() ? "#30363d" : "#d0d7de";
    }

    public static String textPrimaryHex() {
        return isDark() ? "#e6edf3" : "#1f2328";
    }

    public static String textSecondaryHex() {
        return isDark() ? "#8d96a0" : "#656d76";
    }

    public static String accentHex() {
        return isDark() ? "#4493f8" : "#0969da";
    }

    public static String successHex() {
        return isDark() ? "#3fb950" : "#1a7f37";
    }

    public static String warningHex() {
        return isDark() ? "#d29922" : "#9a6700";
    }

    public static String dangerHex() {
        return isDark() ? "#f85149" : "#cf222e";
    }

    public static String getFontFamilyName() {
        return fontFamilyName;
    }
}
