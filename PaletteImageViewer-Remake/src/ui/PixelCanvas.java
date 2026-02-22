package ui;

import app.AppController;
import app.AppState;
import model.*;
import undo.PixelStrokeCommand;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

public class PixelCanvas extends JComponent {

    private final ProjectModel project;
    private final AppController controller;

    private TexturePaint checkerPaint;

    // ===== 一笔 undo =====
    private PixelStrokeCommand currentStroke;
    private Integer lastPx, lastPy;

    // ===== Overlay transform =====
    private enum DragMode { NONE, MOVE, SCALE_NW, SCALE_NE, SCALE_SW, SCALE_SE }
    private DragMode dragMode = DragMode.NONE;

    private Point dragStartMouse;
    private int dragStartOffsetX, dragStartOffsetY;
    private double dragStartScale;
    private Point fixedCorner;

    private static final int HANDLE_SIZE = 8;

    // ===== 点击回调（hex 跳转）=====
    public interface PixelClickListener {
        void onPixelClick(int byteOffset);
    }
    private PixelClickListener clickListener;

    // ===== 吸管回调（同步 spinner）=====
    public interface PickColorListener {
        void onPick(int index);
    }
    private PickColorListener pickListener;

    public PixelCanvas(ProjectModel project, AppController controller) {
        this.project = project;
        this.controller = controller;

        setOpaque(false);
        setFocusable(true);
        rebuildCheckerPaint();

        MouseAdapter ma = new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (!project.readyForDraw()) return;

                // Alt/Option + 左键：吸管取色
                if (SwingUtilities.isLeftMouseButton(e) && e.isAltDown()) {
                    int[] pxy = toPixelXY(e.getX(), e.getY());
                    if (pxy != null) {
                        int idx = project.image.getIndexAt(pxy[0], pxy[1]);
                        controller.state.setSelectedIndex(idx);
                        if (pickListener != null) pickListener.onPick(idx);
                        project.changed();
                    }
                    return;
                }

                // Transform
                if (controller.state.getTool() == AppState.Tool.TRANSFORM && project.overlay.hasImage()) {
                    beginTransform(e);
                    repaint();
                    return;
                }

                // 画笔/橡皮：开始一笔
                if (SwingUtilities.isLeftMouseButton(e)) {
                    currentStroke = new PixelStrokeCommand(
                            controller.state.getTool() == AppState.Tool.ERASER ? "EraserStroke" : "BrushStroke",
                            project.image
                    );

                    int[] pxy = toPixelXY(e.getX(), e.getY());
                    if (pxy != null) {
                        lastPx = pxy[0];
                        lastPy = pxy[1];
                        paintBrushAt(lastPx, lastPy);
                        project.changed();
                        repaint();
                    }
                }

                // 右键：定位 hex
                if (SwingUtilities.isRightMouseButton(e)) {
                    fireClickOffset(e.getX(), e.getY());
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!project.readyForDraw()) return;

                if (dragMode != DragMode.NONE) {
                    doTransformDrag(e);
                    project.changed();
                    repaint();
                    return;
                }

                if (currentStroke == null) return;

                int[] pxy = toPixelXY(e.getX(), e.getY());
                if (pxy == null) return;

                int cx = pxy[0], cy = pxy[1];
                drawLine(lastPx, lastPy, cx, cy);
                lastPx = cx;
                lastPy = cy;

                project.changed();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (dragMode != DragMode.NONE) {
                    dragMode = DragMode.NONE;
                    repaint();
                    return;
                }

                // 结束一笔：入 history（一个 undo 单位）
                if (currentStroke != null && !currentStroke.isEmpty()) {
                    controller.history.push(currentStroke);
                }
                currentStroke = null;
                lastPx = lastPy = null;
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    fireClickOffset(e.getX(), e.getY());
                }
            }
        };

        addMouseListener(ma);
        addMouseMotionListener(ma);
    }

    public void setPixelClickListener(PixelClickListener l) {
        clickListener = l;
    }

    public void setPickColorListener(PickColorListener l) {
        pickListener = l;
    }

    public int getZoom() {
        return controller.state.getZoom();
    }

    @Override
    public Dimension getPreferredSize() {
        if (!project.image.isReady()) return new Dimension(800, 600);
        int z = getZoom();
        return new Dimension(project.image.getWidth() * z, project.image.getHeight() * z);
    }

    public void rebuildCheckerPaint() {
        int tile = Math.max(1, getZoom());
        BufferedImage bi = new BufferedImage(tile * 2, tile * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bi.createGraphics();
        try {
            Color c1 = new Color(200,200,200);
            Color c2 = new Color(140,140,140);
            g.setColor(c1);
            g.fillRect(0,0,tile,tile);
            g.fillRect(tile,tile,tile,tile);
            g.setColor(c2);
            g.fillRect(tile,0,tile,tile);
            g.fillRect(0,tile,tile,tile);
        } finally {
            g.dispose();
        }
        checkerPaint = new TexturePaint(bi, new Rectangle(0,0,bi.getWidth(), bi.getHeight()));
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (!project.readyForDraw()) return;

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            IndexedImageModel img = project.image;
            PaletteModel pal = project.palette;

            int z = getZoom();
            int canvasW = img.getWidth() * z;
            int canvasH = img.getHeight() * z;

            // 只画画布范围（画布外由 viewport 背景显示）
            g2.setPaint(checkerPaint);
            g2.fillRect(0, 0, canvasW, canvasH);

            Rectangle clip = g2.getClipBounds();
            Rectangle drawArea = clip.intersection(new Rectangle(0,0,canvasW,canvasH));

            if (!drawArea.isEmpty()) {
                int x0 = drawArea.x / z;
                int y0 = drawArea.y / z;
                int x1 = Math.min(img.getWidth()-1, (drawArea.x + drawArea.width) / z);
                int y1 = Math.min(img.getHeight()-1,(drawArea.y + drawArea.height) / z);

                boolean transparent0 = controller.state.isIndex0Transparent();

                for (int y = y0; y <= y1; y++) {
                    for (int x = x0; x <= x1; x++) {
                        int idx = img.getIndexAt(x, y);
                        if (transparent0 && idx == 0) continue;
                        g2.setColor(pal.getColor(idx));
                        g2.fillRect(x * z, y * z, z, z);
                    }
                }
            }

            paintOverlay(g2);

        } finally {
            g2.dispose();
        }
    }

    private void paintOverlay(Graphics2D g2) {
        OverlayImageModel ov = project.overlay;
        if (!ov.hasImage()) return;

        int zoom = getZoom();
        double scale = ov.getScale();
        int pixelSize = Math.max(1, (int)Math.round(zoom * scale));

        Rectangle bounds = ov.getBounds(zoom);

        for (int oy = 0; oy < ov.getImageH(); oy++) {
            for (int ox = 0; ox < ov.getImageW(); ox++) {
                int sx = bounds.x + ox * pixelSize;
                int sy = bounds.y + oy * pixelSize;

                int argb;
                if (controller.state.isShowOverlayOriginal()) {
                    argb = ov.getOriginalARGB(ox, oy);
                } else {
                    int q = ov.getQuantizedIndex(ox, oy);
                    if (q < 0) continue;
                    argb = project.palette.getColor(q).getRGB();
                    argb |= 0xFF000000;
                }

                int a = (argb >>> 24) & 0xFF;
                if (a < 10) continue;

                g2.setColor(new Color(argb, true));
                g2.fillRect(sx, sy, pixelSize, pixelSize);
            }
        }

        if (controller.state.getTool() == AppState.Tool.TRANSFORM) {
            drawTransformFrame(g2, bounds);
        }
    }

    private void drawTransformFrame(Graphics2D g2, Rectangle r) {
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2));
        g2.drawRect(r.x, r.y, r.width, r.height);

        drawHandle(g2, r.x, r.y);
        drawHandle(g2, r.x + r.width, r.y);
        drawHandle(g2, r.x, r.y + r.height);
        drawHandle(g2, r.x + r.width, r.y + r.height);
    }

    private void drawHandle(Graphics2D g2, int x, int y) {
        int hs = HANDLE_SIZE;
        g2.fillRect(x - hs/2, y - hs/2, hs, hs);
    }

    private void beginTransform(MouseEvent e) {
        OverlayImageModel ov = project.overlay;
        Rectangle r = ov.getBounds(getZoom());

        dragStartMouse = e.getPoint();
        dragStartOffsetX = ov.getOffsetX();
        dragStartOffsetY = ov.getOffsetY();
        dragStartScale = ov.getScale();

        dragMode = hitTestHandle(r, e.getPoint());
        if (dragMode == DragMode.NONE && r.contains(e.getPoint())) {
            dragMode = DragMode.MOVE;
        }
        fixedCorner = computeFixedCorner(r, dragMode);
    }

    private void doTransformDrag(MouseEvent e) {
        OverlayImageModel ov = project.overlay;
        int zoom = getZoom();

        int dx = e.getX() - dragStartMouse.x;
        int dy = e.getY() - dragStartMouse.y;

        if (dragMode == DragMode.MOVE) {
            ov.setOffset(dragStartOffsetX + dx, dragStartOffsetY + dy);
            return;
        }

        if (fixedCorner == null) return;

        double distX = Math.abs(e.getX() - fixedCorner.x);
        double distY = Math.abs(e.getY() - fixedCorner.y);

        double newScale = Math.max(distX / (zoom * ov.getImageW()),
                distY / (zoom * ov.getImageH()));
        newScale = Math.max(0.05, Math.min(64.0, newScale));
        ov.setScale(newScale);
    }

    private DragMode hitTestHandle(Rectangle r, Point p) {
        if (near(p, new Point(r.x, r.y))) return DragMode.SCALE_NW;
        if (near(p, new Point(r.x + r.width, r.y))) return DragMode.SCALE_NE;
        if (near(p, new Point(r.x, r.y + r.height))) return DragMode.SCALE_SW;
        if (near(p, new Point(r.x + r.width, r.y + r.height))) return DragMode.SCALE_SE;
        return DragMode.NONE;
    }

    private boolean near(Point a, Point b) {
        return Math.abs(a.x - b.x) <= HANDLE_SIZE && Math.abs(a.y - b.y) <= HANDLE_SIZE;
    }

    private Point computeFixedCorner(Rectangle r, DragMode m) {
        return switch (m) {
            case SCALE_NW -> new Point(r.x + r.width, r.y + r.height);
            case SCALE_NE -> new Point(r.x, r.y + r.height);
            case SCALE_SW -> new Point(r.x + r.width, r.y);
            case SCALE_SE -> new Point(r.x, r.y);
            default -> null;
        };
    }

    private int[] toPixelXY(int sx, int sy) {
        int z = getZoom();
        int x = sx / z;
        int y = sy / z;
        if (x < 0 || y < 0 || x >= project.image.getWidth() || y >= project.image.getHeight())
            return null;
        return new int[]{x, y};
    }

    private void drawLine(int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;

        while (true) {
            paintBrushAt(x0, y0);
            if (x0 == x1 && y0 == y1) break;
            int e2 = err << 1;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 <  dx) { err += dx; y0 += sy; }
        }
    }

    private void paintBrushAt(int x, int y) {
        int size = controller.state.getBrushSize();
        int half = size / 2;

        int newIdx = controller.state.getTool() == AppState.Tool.ERASER
                ? 0
                : controller.state.getSelectedIndex();

        for (int yy = y - half; yy < y - half + size; yy++) {
            for (int xx = x - half; xx < x - half + size; xx++) {
                if (xx < 0 || yy < 0 || xx >= project.image.getWidth() || yy >= project.image.getHeight())
                    continue;

                int oldIdx = project.image.getIndexAt(xx, yy);
                if (oldIdx == newIdx) continue;

                project.image.setIndexAt(xx, yy, newIdx);
                if (currentStroke != null) currentStroke.addDelta(xx, yy, oldIdx, newIdx);
            }
        }
    }

    private void fireClickOffset(int sx, int sy) {
        int[] pxy = toPixelXY(sx, sy);
        if (pxy == null) return;
        int pixelIndex = pxy[1] * project.image.getWidth() + pxy[0];
        int byteOffset = pixelIndex / 2;
        if (clickListener != null) clickListener.onPixelClick(byteOffset);
    }
}
