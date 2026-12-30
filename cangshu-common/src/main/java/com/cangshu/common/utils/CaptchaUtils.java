package com.cangshu.common.utils;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 算术验证码生成（JDK 25 record 承载结果）。
 */
public final class CaptchaUtils {

    private static final int WIDTH = 160;
    private static final int HEIGHT = 60;
    private static final int LINE_COUNT = 24;
    private static final int DOT_COUNT = 90;
    private static final ThreadLocalRandom RANDOM = ThreadLocalRandom.current();

    /** 验证码结果：code 为答案，imageBase64 可直接用于前端 img src */
    public record CaptchaResult(String code, String imageBase64) {
    }

    private CaptchaUtils() {
    }

    public static CaptchaResult generate() {
        int operand1 = RANDOM.nextInt(1, 10);
        int operand2 = RANDOM.nextInt(1, 10);
        String operator = switch (RANDOM.nextInt(3)) {
            case 0 -> "+";
            case 1 -> "-";
            default -> "x";
        };
        if ("-".equals(operator) && operand1 < operand2) {
            int tmp = operand1;
            operand1 = operand2;
            operand2 = tmp;
        }
        int answer = switch (operator) {
            case "+" -> operand1 + operand2;
            case "-" -> operand1 - operand2;
            default -> operand1 * operand2;
        };
        String text = operand1 + " " + operator + " " + operand2 + " = ?";
        return new CaptchaResult(String.valueOf(answer), draw(text));
    }

    private static String draw(String text) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(new Color(245, 248, 250));
            graphics.fillRect(0, 0, WIDTH, HEIGHT);

            // 干扰线
            for (int i = 0; i < LINE_COUNT; i++) {
                graphics.setColor(randomColor(130, 220));
                graphics.drawLine(
                        RANDOM.nextInt(WIDTH), RANDOM.nextInt(HEIGHT),
                        RANDOM.nextInt(WIDTH), RANDOM.nextInt(HEIGHT));
            }
            // 噪点
            for (int i = 0; i < DOT_COUNT; i++) {
                graphics.setColor(randomColor(130, 220));
                graphics.fillOval(RANDOM.nextInt(WIDTH), RANDOM.nextInt(HEIGHT), 2, 2);
            }
            // 文字（轻微错位晃动）
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 38));
            int x = 12;
            for (char c : text.toCharArray()) {
                graphics.setColor(randomColor(20, 110));
                int y = 42 + RANDOM.nextInt(-6, 7);
                graphics.drawString(String.valueOf(c), x, y);
                x += 18 + RANDOM.nextInt(4);
            }
        } finally {
            graphics.dispose();
        }
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "jpeg", out);
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("生成验证码失败", e);
        }
    }

    private static Color randomColor(int min, int max) {
        int range = max - min;
        return new Color(
                min + RANDOM.nextInt(range),
                min + RANDOM.nextInt(range),
                min + RANDOM.nextInt(range));
    }
}