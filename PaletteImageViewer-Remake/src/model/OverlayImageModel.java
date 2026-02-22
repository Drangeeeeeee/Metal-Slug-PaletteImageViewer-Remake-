package model;

import java.awt.*;
import java.awt.image.BufferedImage;

public class OverlayImageModel {

    private BufferedImage original;
    private int[][] quantized; // -1 表示透明
    private int offsetX = 0;
    private int offsetY = 0;
    private double scale = 1.0;

    public boolean hasImage() {
        return original != null;
    }

    public void setImage(BufferedImage img) {
        this.original = img;
        if (img != null) {
            this.quantized = new int[img.getHeight()][img.getWidth()];
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    quantized[y][x] = -1;
                }
            }
        } else {
            this.quantized = null;
        }
    }

    public int getImageW() { return original == null ? 0 : original.getWidth(); }
    public int getImageH() { return original == null ? 0 : original.getHeight(); }

    public int getOriginalARGB(int x, int y) {
        return original.getRGB(x, y);
    }

    public void setQuantizedIndex(int x, int y, int idx) {
        if (quantized == null) return;
        quantized[y][x] = idx;
    }

    public int getQuantizedIndex(int x, int y) {
        if (quantized == null) return -1;
        return quantized[y][x];
    }

    public void clear() {
        original = null;
        quantized = null;
        offsetX = offsetY = 0;
        scale = 1.0;
    }

    public int getOffsetX() { return offsetX; }
    public int getOffsetY() { return offsetY; }

    public void setOffset(int x, int y) {
        offsetX = x;
        offsetY = y;
    }

    public double getScale() { return scale; }
    public void setScale(double s) { scale = s; }

    public Rectangle getBounds(int zoom) {
        if (!hasImage()) return new Rectangle(0,0,0,0);
        int pixelSize = Math.max(1, (int)Math.round(zoom * scale));
        int w = getImageW() * pixelSize;
        int h = getImageH() * pixelSize;
        return new Rectangle(offsetX, offsetY, w, h);
    }

    public void flipHorizontal() {
        if (!hasImage()) return;

        int w = getImageW();
        int h = getImageH();

        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[][] q2 = (quantized == null) ? null : new int[h][w];

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int sx = w - 1 - x;
                dst.setRGB(x, y, original.getRGB(sx, y));
                if (q2 != null) q2[y][x] = quantized[y][sx];
            }
        }
        original = dst;
        quantized = q2;
    }

    public void flipVertical() {
        if (!hasImage()) return;

        int w = getImageW();
        int h = getImageH();

        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[][] q2 = (quantized == null) ? null : new int[h][w];

        for (int y = 0; y < h; y++) {
            int sy = h - 1 - y;
            for (int x = 0; x < w; x++) {
                dst.setRGB(x, y, original.getRGB(x, sy));
                if (q2 != null) q2[y][x] = quantized[sy][x];
            }
        }
        original = dst;
        quantized = q2;
    }
}
