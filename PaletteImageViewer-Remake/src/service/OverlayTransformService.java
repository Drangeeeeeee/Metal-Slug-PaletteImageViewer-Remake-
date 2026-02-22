package service;

import java.awt.*;

public class OverlayTransformService {

    public enum DragMode {
        NONE,
        MOVE,
        SCALE_NW, SCALE_NE, SCALE_SW, SCALE_SE
    }

    public static class Transform {
        public int offsetX, offsetY;
        public double scale;

        public Transform(int offsetX, int offsetY, double scale) {
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.scale = scale;
        }
    }

    private final int handleSize = 10;

    public int getHandleSize() { return handleSize; }

    public DragMode hitTest(Rectangle bounds, Point p) {
        Rectangle nw = handleRect(bounds.x, bounds.y);
        Rectangle ne = handleRect(bounds.x + bounds.width, bounds.y);
        Rectangle sw = handleRect(bounds.x, bounds.y + bounds.height);
        Rectangle se = handleRect(bounds.x + bounds.width, bounds.y + bounds.height);

        if (nw.contains(p)) return DragMode.SCALE_NW;
        if (ne.contains(p)) return DragMode.SCALE_NE;
        if (sw.contains(p)) return DragMode.SCALE_SW;
        if (se.contains(p)) return DragMode.SCALE_SE;
        if (bounds.contains(p)) return DragMode.MOVE;
        return DragMode.NONE;
    }

    private Rectangle handleRect(int cx, int cy) {
        int s = handleSize + 6;
        return new Rectangle(cx - s / 2, cy - s / 2, s, s);
    }

    /**
     * 角缩放（等比）：根据拖动角点与锚点的距离计算 newScale，并修正 offset 保持锚点不动。
     * @param mode   拖动的角
     * @param mouse  当前鼠标点
     * @param zoom   画布缩放（像素->屏幕）
     * @param imgW   overlay 原图宽
     * @param imgH   overlay 原图高
     * @param cur    当前 bounds（屏幕）
     * @param curOffsetX 当前 offsetX
     * @param curOffsetY 当前 offsetY
     * @param curScale   当前 scale
     */
    public Transform scaleByCorner(DragMode mode,
                                   Point mouse,
                                   int zoom,
                                   int imgW, int imgH,
                                   Rectangle cur,
                                   int curOffsetX, int curOffsetY,
                                   double curScale) {
        int left = cur.x;
        int top = cur.y;
        int right = cur.x + cur.width;
        int bottom = cur.y + cur.height;

        int ax, ay; // anchor
        int nLeft = left, nTop = top, nRight = right, nBottom = bottom;

        switch (mode) {
            case SCALE_SE -> { ax = left; ay = top; nRight = mouse.x; nBottom = mouse.y; }
            case SCALE_SW -> { ax = right; ay = top; nLeft = mouse.x; nBottom = mouse.y; }
            case SCALE_NE -> { ax = left; ay = bottom; nRight = mouse.x; nTop = mouse.y; }
            case SCALE_NW -> { ax = right; ay = bottom; nLeft = mouse.x; nTop = mouse.y; }
            default -> { return new Transform(curOffsetX, curOffsetY, curScale); }
        }

        int newW = Math.max(1, Math.abs(nRight - nLeft));
        int newH = Math.max(1, Math.abs(nBottom - nTop));

        double sByW = (double) newW / (double) (imgW * zoom);
        double sByH = (double) newH / (double) (imgH * zoom);
        double newScale = Math.max(0.05, Math.min(64.0, Math.min(sByW, sByH)));

        int dispW = Math.max(1, (int) Math.round(imgW * zoom * newScale));
        int dispH = Math.max(1, (int) Math.round(imgH * zoom * newScale));

        int newOffsetX = curOffsetX;
        int newOffsetY = curOffsetY;

        switch (mode) {
            case SCALE_SE -> { newOffsetX = ax; newOffsetY = ay; }
            case SCALE_SW -> { newOffsetX = ax - dispW; newOffsetY = ay; }
            case SCALE_NE -> { newOffsetX = ax; newOffsetY = ay - dispH; }
            case SCALE_NW -> { newOffsetX = ax - dispW; newOffsetY = ay - dispH; }
        }

        return new Transform(newOffsetX, newOffsetY, newScale);
    }
}
