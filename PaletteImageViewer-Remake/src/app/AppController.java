package app;

import model.*;
import service.FileService;
import service.QuantizeService;
import undo.History;
import undo.OverlayApplyCommand;
import undo.PaletteEditCommand;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

public class AppController {

    public final ProjectModel project;
    public final History history = new History();
    public final AppState state = new AppState();

    public final FileService files;
    public final QuantizeService quantize = new QuantizeService();

    public AppController(ProjectModel p) {
        project = p;
        files = new FileService("/Users/muringsen/Desktop/Metal Slug");
    }

    public void openImage(File f) throws Exception {
        project.image.load(f);
        project.image.setWidth(state.getImageWidth());
        history.clear();
        project.changed();
    }

    public void saveImage() throws Exception {
        project.image.save();
        project.changed();
    }

    public void openPalette(File f) throws Exception {
        project.palette.load(f);
        rebuildOverlayQuantized();
        project.changed();
    }

    public void savePalette() throws Exception {
        project.palette.save();
        project.changed();
    }

    public void setPaletteOffsetHex(String hex) {
        project.palette.setStartOffsetHex(hex);
        rebuildOverlayQuantized();
        project.changed();
    }

    public void setPaletteOffset(int offset) {
        project.palette.setStartOffset(offset);
        rebuildOverlayQuantized();
        project.changed();
    }

    // =========================
    // ✅ 调色板编辑（进入同一 History 撤销栈）
    // =========================

    /** Raw16 编辑：一次修改=一个 undo 单位 */
    public void editPaletteRaw16(int index, int newRaw16) {
        PaletteModel palette = project.palette;
        if (!palette.isReady()) return;

        int oldRaw16 = palette.getColorRaw16(index) & 0x7FFF;
        int nr = newRaw16 & 0x7FFF;

        if (oldRaw16 == nr) return;

        PaletteEditCommand cmd = new PaletteEditCommand(palette, index, oldRaw16, nr);
        history.push(cmd);   // ✅ 进入统一撤销栈
        cmd.redo();          // ✅ 立即应用

        rebuildOverlayQuantized();
        project.changed();
    }

    /** RGB 编辑：RGB -> BGR555（四舍五入）-> raw16，然后作为一个 undo 单位 */
    public void editPaletteRGB(int index, Color rgb) {
        if (rgb == null) return;
        PaletteModel palette = project.palette;
        if (!palette.isReady()) return;

        int oldRaw16 = palette.getColorRaw16(index) & 0x7FFF;
        int nr = PaletteModel.toRaw16Bgr555(rgb) & 0x7FFF;

        if (oldRaw16 == nr) return;

        PaletteEditCommand cmd = new PaletteEditCommand(palette, index, oldRaw16, nr);
        history.push(cmd);
        cmd.redo();

        rebuildOverlayQuantized();
        project.changed();
    }

    // =========================

    public void importOverlay(BufferedImage img) {
        project.overlay.setImage(img);
        project.overlay.setOffset(0, 0);
        project.overlay.setScale(1.0);
        rebuildOverlayQuantized();
        project.changed();
    }

    /** 导入 overlay：以当前视图中心为位置 */
    public void importOverlay(BufferedImage img, ui.PixelCanvas canvas) {
        project.overlay.setImage(img);

        Rectangle vr = canvas.getVisibleRect();
        int zoom = state.getZoom();

        int centerX = vr.x + vr.width / 2;
        int centerY = vr.y + vr.height / 2;

        int w = project.overlay.getImageW();
        int h = project.overlay.getImageH();

        int ox = centerX - (w * zoom) / 2;
        int oy = centerY - (h * zoom) / 2;

        project.overlay.setOffset(ox, oy);
        project.overlay.setScale(1.0);

        rebuildOverlayQuantized();
        project.changed();
    }

    public void toggleOverlayOriginal() {
        state.setShowOverlayOriginal(!state.isShowOverlayOriginal());
        project.changed();
    }

    /**
     * 把 overlay 原图量化到当前 palette
     *
     * 目标：
     *  - 保留外轮廓透明（与边界连通的 alpha==0 区域）：idx=-1（跳过，不覆盖底图）
     *  - 忽略内部透明洞（不与边界连通的 alpha==0）：当作实心参与量化（防止主体内部被挖空）
     *  - 量化时忽略 alpha，只用 RGB 做最近色匹配（更稳定）
     */
    public void rebuildOverlayQuantized() {
        if (!project.overlay.hasImage() || !project.palette.isReady()) return;

        OverlayImageModel ov = project.overlay;
        PaletteModel pal = project.palette;

        int w = ov.getImageW();
        int h = ov.getImageH();

        // ✅ 计算“外部透明”掩码：true 表示该像素是外轮廓透明（要跳过）
        boolean[] exteriorTransparent = computeExteriorTransparentMask(ov);

        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int argb = ov.getOriginalARGB(x, y);
                int a = (argb >>> 24) & 0xFF;

                // ✅ 只有“外部透明”才跳过；内部透明洞不跳过
                if (a == 0 && exteriorTransparent[row + x]) {
                    ov.setQuantizedIndex(x, y, -1);
                    continue;
                }

                // ✅ 忽略 alpha，用 RGB 量化（防止半透明/透明像素造成洞）
                int rgb = argb & 0x00FFFFFF;
                Color c = new Color(rgb);

                int idx = quantize.quantize(c, pal).index;
                ov.setQuantizedIndex(x, y, idx);
            }
        }
    }

    /**
     * 计算外部透明掩码（无 lambda 版本，确保编译通过）
     * exterior[i] = true 代表该像素属于：
     *  - alpha==0
     *  - 且与图片边界连通的透明区域（外轮廓透明）
     *
     * 内部透明洞（alpha==0 但无法连到边界）不会被标记。
     */
    private boolean[] computeExteriorTransparentMask(OverlayImageModel ov) {
        int w = ov.getImageW();
        int h = ov.getImageH();
        int n = w * h;

        boolean[] exterior = new boolean[n];
        int[] q = new int[n];
        int qs = 0, qe = 0;

        // 1) 从四条边入队：所有 alpha==0 的边界像素
        for (int x = 0; x < w; x++) {
            // top (y=0)
            int idxTop = x;
            if (!exterior[idxTop]) {
                int a = (ov.getOriginalARGB(x, 0) >>> 24) & 0xFF;
                if (a == 0) { exterior[idxTop] = true; q[qe++] = idxTop; }
            }

            // bottom (y=h-1)
            int idxBot = (h - 1) * w + x;
            if (!exterior[idxBot]) {
                int a = (ov.getOriginalARGB(x, h - 1) >>> 24) & 0xFF;
                if (a == 0) { exterior[idxBot] = true; q[qe++] = idxBot; }
            }
        }

        for (int y = 0; y < h; y++) {
            // left (x=0)
            int idxLeft = y * w;
            if (!exterior[idxLeft]) {
                int a = (ov.getOriginalARGB(0, y) >>> 24) & 0xFF;
                if (a == 0) { exterior[idxLeft] = true; q[qe++] = idxLeft; }
            }

            // right (x=w-1)
            int idxRight = y * w + (w - 1);
            if (!exterior[idxRight]) {
                int a = (ov.getOriginalARGB(w - 1, y) >>> 24) & 0xFF;
                if (a == 0) { exterior[idxRight] = true; q[qe++] = idxRight; }
            }
        }

        // 2) BFS 扩散：4 邻域
        while (qs < qe) {
            int idx = q[qs++];
            int x = idx % w;
            int y = idx / w;

            // left
            if (x > 0) {
                int ni = idx - 1;
                if (!exterior[ni]) {
                    int a = (ov.getOriginalARGB(x - 1, y) >>> 24) & 0xFF;
                    if (a == 0) { exterior[ni] = true; q[qe++] = ni; }
                }
            }
            // right
            if (x < w - 1) {
                int ni = idx + 1;
                if (!exterior[ni]) {
                    int a = (ov.getOriginalARGB(x + 1, y) >>> 24) & 0xFF;
                    if (a == 0) { exterior[ni] = true; q[qe++] = ni; }
                }
            }
            // up
            if (y > 0) {
                int ni = idx - w;
                if (!exterior[ni]) {
                    int a = (ov.getOriginalARGB(x, y - 1) >>> 24) & 0xFF;
                    if (a == 0) { exterior[ni] = true; q[qe++] = ni; }
                }
            }
            // down
            if (y < h - 1) {
                int ni = idx + w;
                if (!exterior[ni]) {
                    int a = (ov.getOriginalARGB(x, y + 1) >>> 24) & 0xFF;
                    if (a == 0) { exterior[ni] = true; q[qe++] = ni; }
                }
            }
        }

        return exterior;
    }

    /** Apply overlay：一次性命令（一个 undo 单位） */
    public void applyOverlay() {
        if (!project.readyForDraw()) return;
        if (!project.overlay.hasImage()) return;

        IndexedImageModel img = project.image;
        OverlayImageModel ov = project.overlay;

        int zoom = state.getZoom();
        Rectangle r = ov.getBounds(zoom);

        int canvasW = img.getWidth();
        int canvasH = img.getHeight();

        int x0 = Math.max(0, r.x / zoom);
        int y0 = Math.max(0, r.y / zoom);
        int x1 = Math.min(canvasW - 1, (r.x + r.width - 1) / zoom);
        int y1 = Math.min(canvasH - 1, (r.y + r.height - 1) / zoom);

        if (x0 > x1 || y0 > y1) {
            ov.clear();
            project.changed();
            return;
        }

        OverlayApplyCommand cmd = new OverlayApplyCommand(img);

        double s = ov.getScale();
        int pixelSize = Math.max(1, (int) Math.round(zoom * s));
        int halfZoom = zoom / 2;

        for (int ty = y0; ty <= y1; ty++) {
            for (int tx = x0; tx <= x1; tx++) {
                int centerPx = tx * zoom + halfZoom;
                int centerPy = ty * zoom + halfZoom;

                int relX = centerPx - r.x;
                int relY = centerPy - r.y;

                int ox = relX / pixelSize;
                int oy = relY / pixelSize;
                if (ox < 0 || oy < 0 || ox >= ov.getImageW() || oy >= ov.getImageH()) continue;

                int idx = ov.getQuantizedIndex(ox, oy);
                if (idx < 0) continue;

                int oldIdx = img.getIndexAt(tx, ty);
                if (oldIdx == idx) continue;

                cmd.addDelta(tx, ty, oldIdx, idx);
            }
        }

        if (!cmd.isEmpty()) {
            history.push(cmd);
        }

        ov.clear();
        project.changed();
    }

    // overlay transform
    public void flipOverlayHorizontal() {
        if (!project.overlay.hasImage()) return;
        project.overlay.flipHorizontal();
        rebuildOverlayQuantized();
        project.changed();
    }

    public void flipOverlayVertical() {
        if (!project.overlay.hasImage()) return;
        project.overlay.flipVertical();
        rebuildOverlayQuantized();
        project.changed();
    }
}
