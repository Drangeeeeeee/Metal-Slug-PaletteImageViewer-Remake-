package ui;

import model.IndexedImageModel;

import javax.swing.*;
import java.awt.*;

public class LineNumberGutter extends JComponent {

    private final IndexedImageModel image;
    private final PixelCanvas canvas;

    public LineNumberGutter(IndexedImageModel img, PixelCanvas canvas) {
        this.image = img;
        this.canvas = canvas;
        setPreferredSize(new Dimension(84, 100));
        setFont(new Font("Consolas", Font.PLAIN, 12));
        setOpaque(true);
        setBackground(new Color(35, 35, 35));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (!image.isReady()) return;

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());

            int z = Math.max(1, canvas.getZoom());

            // ✅ 真实 viewport 滚动位置（关键修复点）
            JViewport vp = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, canvas);
            int viewY = (vp != null) ? vp.getViewPosition().y : 0;

            int firstRow = Math.max(0, viewY / z);
            int visibleRows = Math.max(1, getHeight() / z + 2);
            int lastRow = Math.min(image.getHeight() - 1, firstRow + visibleRows);

            g2.setColor(new Color(210, 210, 210));
            FontMetrics fm = g2.getFontMetrics();

            for (int row = firstRow; row <= lastRow; row++) {
                int byteOffset = (row * image.getWidth()) / 2; // 4bpp: 2px/byte
                String s = String.format("%06X", byteOffset);

                // 这一行在 gutter 的 y（相对 viewport 的 top）
                int y = (row - firstRow) * z + fm.getAscent() + 2;
                g2.drawString(s, 8, y);
            }

        } finally {
            g2.dispose();
        }
    }
}
