package app;

import model.*;
import ui.*;
import util.HexDump;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.event.ChangeEvent;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

public class PaletteImageViewer extends JFrame {

    private final IndexedImageModel img = new IndexedImageModel();
    private final PaletteModel pal = new PaletteModel();
    private final OverlayImageModel ov = new OverlayImageModel();
    private final ProjectModel project = new ProjectModel(img, pal, ov);

    private final AppController controller = new AppController(project);

    private PixelCanvas canvas;
    private LineNumberGutter gutter;

    private JTextArea hexArea;
    private JScrollPane hexScroll;

    private PaletteColumnBar paletteBar;

    private JSpinner widthSpinner;
    private JSlider zoomSlider;
    private JLabel zoomLabel;

    private JSlider brushSlider;
    private JLabel brushLabel;

    private JCheckBox index0TransparentCheck;
    private JCheckBox overlayOriginalCheck;

    private JSpinner colorIndexSpinner;

    private JPanel brushColorSwatch;
    private JLabel brushColorLabel;

    private JButton btnFlipH;
    private JButton btnFlipV;

    private JTextField paletteOffsetField;
    private JButton btnPalPrev;
    private JButton btnPalNext;
    private JButton btnPalApply;

    private static final int HEX_BYTES_PER_LINE = 16;
    private static final int HEX_WINDOW_BYTES = 4096;
    private int hexWindowStart = 0;
    private boolean syncing = false;

    private boolean updatingBrushIndex = false;

    public PaletteImageViewer() {
        setTitle("Palette Image Viewer");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1500, 900);
        setLocationRelativeTo(null);

        initUI();
        installShortcuts();
        installCloseGuard();

        project.setOnChange(() -> {
            canvas.rebuildCheckerPaint();
            canvas.revalidate();
            canvas.repaint();
            gutter.repaint();
            paletteBar.repaint();
            updateBrushSwatch();
            updateTransformButtonsEnabled();

            if (pal.isReady()) {
                paletteOffsetField.setText(String.format("%X", pal.getStartOffset()));
            }
        });
    }

    // ===================== ✅ 未保存提示：核心逻辑 =====================

    private boolean hasUnsavedChanges() {
        boolean imgDirty = img.isReady() && img.isDirty();
        boolean palDirty = pal.isReady() && pal.isDirty();
        return imgDirty || palDirty;
    }

    private String dirtySummary() {
        boolean imgDirty = img.isReady() && img.isDirty();
        boolean palDirty = pal.isReady() && pal.isDirty();
        if (imgDirty && palDirty) return "图像与调色板都已修改但未保存。";
        if (imgDirty) return "图像已修改但未保存。";
        if (palDirty) return "调色板已修改但未保存。";
        return "";
    }

    /** 返回 true = 允许继续（丢弃/已保存），false = 取消 */
    private boolean confirmDiscardIfDirty(String actionName) {
        if (!hasUnsavedChanges()) return true;

        Object[] options = {"取消", "不保存继续", "保存后继续"};
        int r = JOptionPane.showOptionDialog(
                this,
                dirtySummary() + "\n\n要在「" + actionName + "」前怎么处理？",
                "未保存的修改",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE,
                null,
                options,
                options[0]
        );

        if (r == 0 || r == JOptionPane.CLOSED_OPTION) { // 取消
            return false;
        }

        if (r == 1) { // 不保存继续
            return true;
        }

        // 保存后继续
        try {
            if (img.isReady() && img.isDirty()) controller.saveImage();
            if (pal.isReady() && pal.isDirty()) controller.savePalette();
            return true;
        } catch (Exception ex) {
            showError("保存失败", ex);
            return false;
        }
    }

    private void installCloseGuard() {
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (confirmDiscardIfDirty("退出程序")) {
                    dispose();
                }
            }
        });
    }

    // ===============================================================

    private void initUI() {
        setLayout(new BorderLayout());

        JPanel topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));

        JButton btnOpenImg = new JButton("打开图像bin");
        JButton btnSaveImg = new JButton("保存图像 ⌘S");
        JButton btnOpenPal = new JButton("打开调色板bin");
        JButton btnSavePal = new JButton("保存调色板 ⌘⇧S");
        JButton btnRefresh = new JButton("刷新");

        JButton btnImportOverlay = new JButton("导入Overlay");
        JButton btnApplyOverlay  = new JButton("应用Overlay (Enter)");

        row1.add(btnOpenImg);
        row1.add(btnSaveImg);
        row1.add(btnOpenPal);
        row1.add(btnSavePal);
        row1.add(btnRefresh);
        row1.add(btnImportOverlay);
        row1.add(btnApplyOverlay);

        row2.add(new JLabel("宽度(px):"));
        widthSpinner = new JSpinner(new SpinnerNumberModel(16, 1, 4096, 1));
        ((JSpinner.DefaultEditor) widthSpinner.getEditor()).getTextField().setColumns(5);
        row2.add(widthSpinner);

        index0TransparentCheck = new JCheckBox("索引0透明");
        index0TransparentCheck.setSelected(true);
        row2.add(index0TransparentCheck);

        overlayOriginalCheck = new JCheckBox("Overlay原色 ⌘P");
        overlayOriginalCheck.setSelected(false);
        row2.add(overlayOriginalCheck);

        row2.add(new JLabel("画笔索引:"));
        colorIndexSpinner = new JSpinner(new SpinnerNumberModel(1, 0, 15, 1));
        ((JSpinner.DefaultEditor) colorIndexSpinner.getEditor()).getTextField().setColumns(3);
        row2.add(colorIndexSpinner);

        row2.add(Box.createHorizontalStrut(10));
        row2.add(new JLabel("调色板 Offset(hex):"));
        paletteOffsetField = new JTextField("0", 6);
        row2.add(paletteOffsetField);

        btnPalPrev = new JButton("上一组");
        btnPalNext = new JButton("下一组");
        btnPalApply = new JButton("应用");
        row2.add(btnPalPrev);
        row2.add(btnPalNext);
        row2.add(btnPalApply);

        zoomLabel = new JLabel("Zoom: 6");
        zoomSlider = new JSlider(1, 64, 6);
        zoomSlider.setPreferredSize(new Dimension(220, 40));
        row2.add(zoomLabel);
        row2.add(zoomSlider);

        brushLabel = new JLabel("笔刷: 1");
        brushSlider = new JSlider(1, 16, 1);
        brushSlider.setPreferredSize(new Dimension(200, 40));
        row2.add(brushLabel);
        row2.add(brushSlider);

        topContainer.add(row1);
        topContainer.add(row2);
        add(topContainer, BorderLayout.NORTH);

        // left tool bar
        JPanel toolBar = new JPanel();
        toolBar.setLayout(new BoxLayout(toolBar, BoxLayout.Y_AXIS));
        toolBar.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        ButtonGroup toolGroup = new ButtonGroup();
        JToggleButton btnBrush = new JToggleButton("画笔");
        JToggleButton btnEraser = new JToggleButton("橡皮");
        JToggleButton btnTransform = new JToggleButton("变换 ⌘T");

        toolGroup.add(btnBrush);
        toolGroup.add(btnEraser);
        toolGroup.add(btnTransform);

        btnBrush.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnEraser.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnTransform.setAlignmentX(Component.CENTER_ALIGNMENT);

        toolBar.add(btnBrush);

        toolBar.add(Box.createVerticalStrut(8));
        brushColorSwatch = new JPanel();
        brushColorSwatch.setPreferredSize(new Dimension(72, 32));
        brushColorSwatch.setMaximumSize(new Dimension(72, 32));
        brushColorSwatch.setBorder(BorderFactory.createLineBorder(Color.BLACK));
        brushColorSwatch.setAlignmentX(Component.CENTER_ALIGNMENT);

        brushColorLabel = new JLabel("IDX");
        brushColorLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        toolBar.add(brushColorSwatch);
        toolBar.add(Box.createVerticalStrut(4));
        toolBar.add(brushColorLabel);

        toolBar.add(Box.createVerticalStrut(12));
        toolBar.add(btnEraser);
        toolBar.add(Box.createVerticalStrut(12));
        toolBar.add(btnTransform);

        toolBar.add(Box.createVerticalStrut(8));
        btnFlipH = new JButton("左右镜像");
        btnFlipV = new JButton("上下镜像");
        btnFlipH.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnFlipV.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnFlipH.setMaximumSize(new Dimension(110, 28));
        btnFlipV.setMaximumSize(new Dimension(110, 28));
        toolBar.add(btnFlipH);
        toolBar.add(Box.createVerticalStrut(6));
        toolBar.add(btnFlipV);

        toolBar.add(Box.createVerticalGlue());
        add(toolBar, BorderLayout.WEST);

        // center canvas
        canvas = new PixelCanvas(project, controller);
        gutter = new LineNumberGutter(img, canvas);

        JScrollPane canvasScroll = new JScrollPane(canvas);
        canvasScroll.setRowHeaderView(gutter);
        canvasScroll.getViewport().setBackground(UIManager.getColor("Panel.background"));
        add(canvasScroll, BorderLayout.CENTER);

        // ✅ 拖拽文件到画布：bin / 图片（注意：拖 bin 也可能丢未保存）
        canvas.setTransferHandler(new TransferHandler() {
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
                    String name = f.getName().toLowerCase();

                    if (name.endsWith(".bin")) {
                        if (!confirmDiscardIfDirty("打开新图像")) return false;
                        controller.openImage(f);
                        widthSpinner.setValue(controller.state.getImageWidth());
                        refreshHexWindow(0, true);
                        project.changed();
                        return true;
                    }

                    if (isImageFile(name)) {
                        BufferedImage bi = ImageIO.read(f);
                        if (bi != null) {
                            controller.importOverlay(bi, canvas);
                            project.changed();
                            return true;
                        }
                    }

                    return false;
                } catch (Exception ex) {
                    showError("拖拽导入失败", ex);
                    return false;
                }
            }
        });

        // 滚动同步 hex
        canvasScroll.getViewport().addChangeListener((ChangeEvent e) -> {
            if (!img.isReady()) return;
            if (syncing) return;

            int zoom = Math.max(1, canvas.getZoom());
            int topRow = canvas.getVisibleRect().y / zoom;
            int byteOffset = (topRow * img.getWidth()) / 2;
            int aligned = (byteOffset / HEX_BYTES_PER_LINE) * HEX_BYTES_PER_LINE;
            refreshHexWindow(aligned, true);
        });

        canvas.setPixelClickListener(byteOff -> {
            int aligned = (byteOff / HEX_BYTES_PER_LINE) * HEX_BYTES_PER_LINE;
            refreshHexWindow(aligned, true);
            jumpHexToLine((byteOff - hexWindowStart) / HEX_BYTES_PER_LINE + 2);
        });

        canvas.setPickColorListener(pickedIdx -> setSelectedIndexFromAnywhere(pickedIdx, true));

        // right hex + palette
        JPanel right = new JPanel(new BorderLayout());

        hexArea = new JTextArea();
        hexArea.setEditable(false);
        hexArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        hexArea.setBackground(new Color(28, 28, 28));
        hexArea.setForeground(new Color(220, 220, 220));
        hexArea.setLineWrap(false);

        hexScroll = new JScrollPane(hexArea);
        hexScroll.setPreferredSize(new Dimension(560, 600));

        paletteBar = new PaletteColumnBar(pal);
        paletteBar.bindController(controller);

        paletteBar.setColorSelectListener(idx -> setSelectedIndexFromAnywhere(idx, true));
        paletteBar.setPaletteFileDropListener(f -> {
            try {
                if (!confirmDiscardIfDirty("打开新调色板")) return;
                controller.openPalette(f);
                paletteOffsetField.setText(String.format("%X", pal.getStartOffset()));
                project.changed();
            } catch (Exception ex) {
                showError("打开调色板失败", ex);
            }
        });

        right.add(hexScroll, BorderLayout.CENTER);
        right.add(paletteBar, BorderLayout.SOUTH);
        add(right, BorderLayout.EAST);

        // bindings
        btnOpenImg.addActionListener(e -> openImage());
        btnSaveImg.addActionListener(e -> {
            try { controller.saveImage(); } catch (Exception ex) { showError("保存图像失败", ex); }
        });

        btnOpenPal.addActionListener(e -> openPalette());
        btnSavePal.addActionListener(e -> {
            try { controller.savePalette(); } catch (Exception ex) { showError("保存调色板失败", ex); }
        });

        btnRefresh.addActionListener(e -> {
            refreshHexWindow(hexWindowStart, true);
            project.changed();
        });

        btnImportOverlay.addActionListener(e -> importOverlay());
        btnApplyOverlay.addActionListener(e -> controller.applyOverlay());

        widthSpinner.addChangeListener(e -> {
            int w = (Integer) widthSpinner.getValue();
            controller.state.setImageWidth(w);
            if (img.isReady()) {
                img.setWidth(w);
                project.changed();
                refreshHexWindow(hexWindowStart, true);
            }
        });

        index0TransparentCheck.addActionListener(e -> {
            controller.state.setIndex0Transparent(index0TransparentCheck.isSelected());
            canvas.repaint();
        });

        overlayOriginalCheck.addActionListener(e -> {
            controller.toggleOverlayOriginal();
            overlayOriginalCheck.setSelected(controller.state.isShowOverlayOriginal());
        });

        zoomSlider.addChangeListener(e -> {
            controller.state.setZoom(zoomSlider.getValue());
            zoomLabel.setText("Zoom: " + zoomSlider.getValue());
            project.changed();
        });

        brushSlider.addChangeListener(e -> {
            controller.state.setBrushSize(brushSlider.getValue());
            brushLabel.setText("笔刷: " + brushSlider.getValue());
        });

        colorIndexSpinner.addChangeListener(e -> {
            if (updatingBrushIndex) return;
            int idx = (Integer) colorIndexSpinner.getValue();
            setSelectedIndexFromAnywhere(idx, false);
        });

        btnBrush.addActionListener(e -> controller.state.setTool(AppState.Tool.BRUSH));
        btnEraser.addActionListener(e -> controller.state.setTool(AppState.Tool.ERASER));
        btnTransform.addActionListener(e -> controller.state.setTool(AppState.Tool.TRANSFORM));

        btnFlipH.addActionListener(e -> { controller.flipOverlayHorizontal(); project.changed(); });
        btnFlipV.addActionListener(e -> { controller.flipOverlayVertical(); project.changed(); });

        btnPalApply.addActionListener(e -> applyPaletteOffsetFromField());
        paletteOffsetField.addActionListener(e -> applyPaletteOffsetFromField());

        btnPalPrev.addActionListener(e -> movePaletteOffset(-0x20));
        btnPalNext.addActionListener(e -> movePaletteOffset(+0x20));

        btnBrush.setSelected(true);
        controller.state.setTool(AppState.Tool.BRUSH);
        controller.state.setZoom(6);
        controller.state.setBrushSize(1);
        controller.state.setSelectedIndex(1);

        updateBrushSwatch();
        updateTransformButtonsEnabled();
    }

    private void applyPaletteOffsetFromField() {
        if (!pal.isReady()) return;
        String s = paletteOffsetField.getText().trim();
        try {
            pal.setStartOffsetHex(s);
            controller.rebuildOverlayQuantized();
            project.changed();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Offset 输入无效：" + ex.getMessage());
        }
    }

    private void movePaletteOffset(int delta) {
        if (!pal.isReady()) return;
        int off = pal.getStartOffset() + delta;
        pal.setStartOffset(off);
        controller.rebuildOverlayQuantized();
        paletteOffsetField.setText(String.format("%X", pal.getStartOffset()));
        project.changed();
    }

    private static boolean isImageFile(String lowerName) {
        return lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")
                || lowerName.endsWith(".bmp") || lowerName.endsWith(".gif") || lowerName.endsWith(".webp");
    }

    private void setSelectedIndexFromAnywhere(int idx, boolean updateSpinner) {
        idx = Math.max(0, Math.min(15, idx));
        controller.state.setSelectedIndex(idx);

        if (updateSpinner) {
            updatingBrushIndex = true;
            try { colorIndexSpinner.setValue(idx); }
            finally { updatingBrushIndex = false; }
        }
        updateBrushSwatch();
        canvas.repaint();
    }

    private void updateBrushSwatch() {
        int idx = controller.state.getSelectedIndex();
        Color c = pal.isReady() ? pal.getColor(idx) : Color.MAGENTA;
        brushColorSwatch.setBackground(c);
        brushColorLabel.setText(String.format("IDX %02d", idx));

        int lum = (c.getRed() * 299 + c.getGreen() * 587 + c.getBlue() * 114) / 1000;
        brushColorLabel.setForeground(lum < 140 ? Color.WHITE : Color.BLACK);
        brushColorSwatch.repaint();
    }

    private void updateTransformButtonsEnabled() {
        boolean ok = project.overlay.hasImage();
        btnFlipH.setEnabled(ok);
        btnFlipV.setEnabled(ok);
    }

    private void openImage() {
        try {
            if (!confirmDiscardIfDirty("打开新图像")) return;
            File f = controller.files.chooseOpenFile(this, "打开图像bin");
            if (f == null) return;
            controller.openImage(f);
            widthSpinner.setValue(controller.state.getImageWidth());
            refreshHexWindow(0, true);
            project.changed();
        } catch (Exception ex) {
            showError("打开图像失败", ex);
        }
    }

    private void openPalette() {
        try {
            if (!confirmDiscardIfDirty("打开新调色板")) return;
            File f = controller.files.chooseOpenFile(this, "打开调色板bin");
            if (f == null) return;
            controller.openPalette(f);
            paletteOffsetField.setText(String.format("%X", pal.getStartOffset()));
            project.changed();
        } catch (Exception ex) {
            showError("打开调色板失败", ex);
        }
    }

    private void importOverlay() {
        try {
            File f = controller.files.chooseOpenFile(this, "导入 Overlay 图片");
            if (f == null) return;
            BufferedImage img2 = ImageIO.read(f);
            if (img2 == null) {
                JOptionPane.showMessageDialog(this, "无法读取该图片文件。");
                return;
            }
            controller.importOverlay(img2, canvas);
            project.changed();
        } catch (Exception ex) {
            showError("导入 Overlay 失败", ex);
        }
    }

    private void refreshHexWindow(int startAligned, boolean scrollToTop) {
        if (!img.isReady()) {
            hexArea.setText("");
            return;
        }

        int maxStart = Math.max(0, img.getBytes().length - HEX_BYTES_PER_LINE);
        int s = Math.max(0, Math.min(maxStart, startAligned));
        s = (s / HEX_BYTES_PER_LINE) * HEX_BYTES_PER_LINE;

        syncing = true;
        try {
            hexWindowStart = s;
            String text = HexDump.dumpRange(img.getBytes(), hexWindowStart, HEX_WINDOW_BYTES, HEX_BYTES_PER_LINE);
            hexArea.setText(text);
            if (scrollToTop) hexArea.setCaretPosition(0);
        } finally {
            syncing = false;
        }
    }

    private void jumpHexToLine(int lineIndex) {
        try {
            var root = hexArea.getDocument().getDefaultRootElement();
            lineIndex = Math.max(0, Math.min(root.getElementCount() - 1, lineIndex));
            int pos = root.getElement(lineIndex).getStartOffset();
            hexArea.setCaretPosition(pos);
        } catch (Exception ignored) { }
    }

    private void installShortcuts() {
        int cmd = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        InputMap im = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getRootPane().getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_S, cmd), "saveImage");
        am.put("saveImage", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                try { controller.saveImage(); } catch (Exception ex) { showError("保存图像失败", ex); }
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_S, cmd | InputEvent.SHIFT_DOWN_MASK), "savePalette");
        am.put("savePalette", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                try { controller.savePalette(); } catch (Exception ex) { showError("保存调色板失败", ex); }
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, cmd), "undo");
        am.put("undo", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                controller.history.undo();
                project.changed();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_Z, cmd | InputEvent.SHIFT_DOWN_MASK), "redo");
        am.put("redo", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                controller.history.redo();
                project.changed();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_P, cmd), "toggleOverlayOriginal");
        am.put("toggleOverlayOriginal", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                controller.toggleOverlayOriginal();
                overlayOriginalCheck.setSelected(controller.state.isShowOverlayOriginal());
                project.changed();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "applyOverlay");
        am.put("applyOverlay", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                controller.applyOverlay();
            }
        });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_T, cmd), "toolTransform");
        am.put("toolTransform", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                controller.state.setTool(AppState.Tool.TRANSFORM);
                project.changed();
            }
        });
    }

    private void showError(String title, Exception ex) {
        JOptionPane.showMessageDialog(
                this,
                title + "：\n" + ex.getMessage(),
                "错误",
                JOptionPane.ERROR_MESSAGE
        );
        ex.printStackTrace();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new PaletteImageViewer().setVisible(true));
    }
}
