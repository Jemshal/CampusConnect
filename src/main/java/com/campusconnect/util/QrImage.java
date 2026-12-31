package com.campusconnect.util;

import static com.campusconnect.exception.CampusException.invalid;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

/** Encodes ASCII check-in URLs as QR Model 2, version 8, error correction L, mask 0. */
public final class QrImage {
    private static final int SIZE = 49;
    private static final int BLOCK_DATA = 97;
    private static final int BLOCK_ECC = 24;
    private final boolean[][] dark = new boolean[SIZE][SIZE];
    private final boolean[][] fixed = new boolean[SIZE][SIZE];

    private QrImage(String url) {
        byte[] bytes = url.getBytes(StandardCharsets.US_ASCII);
        if (!StandardCharsets.US_ASCII.newEncoder().canEncode(url) || bytes.length > 192) {
            throw invalid("The check-in URL exceeds 192 ASCII characters. Set a shorter CAMPUS_BASE_URL.");
        }
        int[] codewords = codewords(bytes);
        drawPatterns();
        drawData(codewords);
    }

    public static String dataUrl(String url) {
        var builder = new QrImage(url);
        int scale = 6;
        int quiet = 4;
        int side = (SIZE + 2 * quiet) * scale;
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_BYTE_BINARY);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, side, side);
        graphics.setColor(Color.BLACK);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (builder.dark[y][x]) graphics.fillRect((x + quiet) * scale, (y + quiet) * scale, scale, scale);
            }
        }
        graphics.dispose();
        try (var out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }

    private static int[] codewords(byte[] input) {
        int[] data = new int[2 * BLOCK_DATA];
        int index = append(data, 0, 4, 4); // Byte mode.
        index = append(data, index, input.length, 8);
        for (byte value : input) index = append(data, index, value & 255, 8);
        index += Math.min(4, data.length * 8 - index);
        for (int i = (index + 7) / 8, pad = 0; i < data.length; i++, pad++) data[i] = pad % 2 == 0 ? 236 : 17;

        int[] generator = new int[BLOCK_ECC];
        generator[BLOCK_ECC - 1] = 1;
        for (int root = 1, degree = 0; degree < BLOCK_ECC; degree++, root = multiply(root, 2)) {
            for (int i = 0; i < BLOCK_ECC; i++) {
                generator[i] = multiply(generator[i], root) ^ (i + 1 < BLOCK_ECC ? generator[i + 1] : 0);
            }
        }
        int[] interleaved = new int[2 * (BLOCK_DATA + BLOCK_ECC)];
        for (int block = 0; block < 2; block++) {
            int[] correction = new int[BLOCK_ECC];
            for (int i = 0; i < BLOCK_DATA; i++) {
                int value = data[block * BLOCK_DATA + i];
                interleaved[2 * i + block] = value;
                int factor = value ^ correction[0];
                for (int j = 0; j < BLOCK_ECC; j++) {
                    correction[j] = (j + 1 < BLOCK_ECC ? correction[j + 1] : 0) ^ multiply(generator[j], factor);
                }
            }
            for (int i = 0; i < BLOCK_ECC; i++) interleaved[2 * (BLOCK_DATA + i) + block] = correction[i];
        }
        return interleaved;
    }

    private static int append(int[] data, int index, int value, int length) {
        for (int bit = length - 1; bit >= 0; bit--, index++) {
            data[index / 8] |= ((value >>> bit) & 1) << (7 - index % 8);
        }
        return index;
    }

    private static int multiply(int a, int b) {
        int value = 0;
        while (b != 0) {
            if ((b & 1) != 0) value ^= a;
            a = (a << 1) ^ ((a & 128) != 0 ? 0x11d : 0);
            b >>>= 1;
        }
        return value;
    }

    private void drawPatterns() {
        for (int i = 0; i < SIZE; i++) {
            set(6, i, i % 2 == 0);
            set(i, 6, i % 2 == 0);
        }
        finder(3, 3);
        finder(SIZE - 4, 3);
        finder(3, SIZE - 4);
        for (int y : new int[]{6, 24, 42}) {
            for (int x : new int[]{6, 24, 42}) {
                if ((x == 6 && y != 24) || (x == 42 && y == 6)) continue;
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) set(x + dx, y + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
                }
            }
        }
        int version = 8;
        int remainder = version;
        for (int i = 0; i < 12; i++) remainder = (remainder << 1) ^ ((remainder >>> 11) * 0x1f25);
        int versionBits = version << 12 | remainder;
        for (int i = 0; i < 18; i++) {
            int a = SIZE - 11 + i % 3;
            int b = i / 3;
            set(a, b, bit(versionBits, i));
            set(b, a, bit(versionBits, i));
        }
        int format = 0x77c4; // L, mask 0.
        for (int i = 0; i <= 5; i++) set(8, i, bit(format, i));
        set(8, 7, bit(format, 6));
        set(8, 8, bit(format, 7));
        set(7, 8, bit(format, 8));
        for (int i = 9; i < 15; i++) set(14 - i, 8, bit(format, i));
        for (int i = 0; i < 8; i++) set(SIZE - 1 - i, 8, bit(format, i));
        for (int i = 8; i < 15; i++) set(8, SIZE - 15 + i, bit(format, i));
        set(8, SIZE - 8, true);
    }

    private void finder(int x, int y) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int distance = Math.max(Math.abs(dx), Math.abs(dy));
                set(x + dx, y + dy, distance != 2 && distance != 4);
            }
        }
    }

    private void drawData(int[] data) {
        int index = 0;
        boolean up = true;
        for (int right = SIZE - 1; right >= 1; right -= 2, up = !up) {
            if (right == 6) right = 5;
            for (int vertical = 0; vertical < SIZE; vertical++) {
                int y = up ? SIZE - 1 - vertical : vertical;
                for (int x = right; x >= right - 1; x--) {
                    if (fixed[y][x]) continue;
                    boolean value = index < data.length * 8 && bit(data[index / 8], 7 - index % 8);
                    dark[y][x] = value ^ ((x + y) % 2 == 0);
                    index++;
                }
            }
        }
        if (index != data.length * 8) throw new IllegalStateException("Incorrect QR data area size");
    }

    private void set(int x, int y, boolean value) {
        if (x >= 0 && x < SIZE && y >= 0 && y < SIZE) {
            dark[y][x] = value;
            fixed[y][x] = true;
        }
    }

    private static boolean bit(int value, int position) { return ((value >>> position) & 1) != 0; }
}
