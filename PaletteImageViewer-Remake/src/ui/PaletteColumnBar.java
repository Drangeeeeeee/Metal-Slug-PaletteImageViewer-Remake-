package ui;

import app.AppController;
import model.PaletteModel;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.List;

public class PaletteColumnBar extends JComponent {

    private final PaletteModel palette;
    private AppController controller;

    public interface ColorSelectListener { void onSelect(int index); }
    public interface PaletteFileDropListener { void onDropPaletteFile(File f); }

    private ColorSelectListener colorListener;
    private PaletteFileDropListener dropListener;

    private static final int HEADER_H = 18;
    private static final int COLOR_H = 32;
    private static final int TEXT_H = 34;

    public PaletteColumnBar(PaletteModel palette) {
        this.palette = palette;
        setPreferredSize(new Dimension(16 * 40, HEADER_H + 2 + COLOR_H + 2 + TEXT_H + 6));

        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!palette.isReady()) return;

                int idx = hitIndex(e.getX(), e.getY());
                if (idx < 0 || idx > 15) return;

                if (SwingUtilities.isLeftMouseButton(e)) {
                    if (colorListener != null) colorListener.onSelect(idx);
                } else if (SwingUtilities.isRightMouseButton(e)) {
                    showContextMenu(e, idx);
                }
            }
        });

        // ✅ 拖拽调色板文件到此区域
        setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }
            @Override @SuppressWarnings("unchecked")
            public boolean importData(TransferSupport support) {
                try {
                    if (!canImport(support)) return false;
                    List<File> files = (List<File>) support.getTransferable()
                            .getTransferData(DataFlavor.javaFileListFlavor);
                    if (files == null || files.isEmpty()) return false;

                    File f = files.get(0);
                    if (dropListener != null) dropListener.onDropPaletteFile(f);
                    return true;
                } catch (Exception ex) {
                    ex.printStackTrace();
                    return false;
                }
            }
        });
    }

    public void bindController(AppController controller) {
        this.controller = controller;
    }

    public void setColorSelectListener(ColorSelectListener l) {
        this.colorListener = l;
    }

    public void setPaletteFileDropListener(PaletteFileDropListener l) {
        this.dropListener = l;
    }

    private int hitIndex(int x, int y) {
        int y0 = HEADER_H + 2;
        int y1 = y0 + COLOR_H;
        if (y < y0 || y > y1 + TEXT_H + 4) return -1;
        int colW = Math.max(1, getWidth() / 16);
        int idx = x / colW;
        if (idx < 0 || idx > 15) return -1;
        return idx;
    }

    private void showContextMenu(MouseEvent e, int idx) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem editRaw = new JMenuItem("编辑 Raw16...");
        editRaw.addActionListener(ev -> {
            String old = String.format("%04X", palette.getColorRaw16(idx));
            String in = JOptionPane.showInputDialog(
                    this,
                    "输入 16-bit 颜色（BGR555），例如 1042 或 0x1042：",
                    old
            );
            if (in == null) return;

            try {
                int v = parseHex(in);

                // ✅ 走 controller => 进入 History
                if (controller != null) controller.editPaletteRaw16(idx, v);
                else palette.setColorRaw16(idx, v);

                repaint();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "格式错误：" + ex.getMessage());
            }
        });

        JMenuItem editRgb = new JMenuItem("编辑 RGB...");
        editRgb.addActionListener(ev -> {
            Color initial = palette.getColor(idx);
            Color chosen = JColorChooser.showDialog(this, "选择颜色（将四舍五入到 BGR555）", initial);
            if (chosen == null) return;

            if (controller != null) controller.editPaletteRGB(idx, chosen);
            else palette.setColorFromRGB(idx, chosen);

            repaint();
        });

        menu.add(editRaw);
        menu.add(editRgb);
        menu.show(this, e.getX(), e.getY());
    }

    private static int parseHex(String s) {
        s = s.trim();
        if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
        s = s.replaceAll("\\s+", "");
        return Integer.parseInt(s, 16);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (!palette.isReady()) return;

        Graphics2D g2 = (Graphics2D) g;

        g2.setColor(new Color(60, 60, 60));
        g2.fillRect(0, 0, getWidth(), HEADER_H);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Consolas", Font.BOLD, 12));
        g2.drawString(String.format("Palette @ 0x%04X", palette.getStartOffset()), 8, 13);

        int colW = Math.max(1, getWidth() / 16);
        int yBase = HEADER_H + 2;

        g2.setFont(new Font("Consolas", Font.PLAIN, 11));

        for (int i = 0; i < 16; i++) {
            int x = i * colW;

            g2.setColor(palette.getColor(i));
            g2.fillRect(x, yBase, colW, COLOR_H);
            g2.setColor(Color.BLACK);
            g2.drawRect(x, yBase, colW, COLOR_H);

            g2.setColor(new Color(245, 245, 245));
            g2.fillRect(x, yBase + COLOR_H + 2, colW, TEXT_H);

            g2.setColor(Color.BLACK);
            g2.drawString(String.format("%02X", i), x + 6, yBase + COLOR_H + 14);
            g2.drawString(String.format("%04X", palette.getColorRaw16(i)), x + 2, yBase + COLOR_H + 28);

            g2.setColor(new Color(210, 210, 210));
            g2.drawRect(x, yBase + COLOR_H + 2, colW, TEXT_H);
        }
    }
}
