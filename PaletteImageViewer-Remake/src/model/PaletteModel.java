package model;

import util.HexUtil;

import java.awt.*;
import java.io.File;
import java.nio.file.Files;

public class PaletteModel {

    private File file;
    private byte[] fileBytes;

    private int startOffset = 0;

    private final Color[] colors = new Color[16];
    private final int[] raw16 = new int[16];

    private boolean ready = false;

    // ✅ dirty：只有真正改了调色板颜色（写回 fileBytes）才置 true
    private boolean dirty = false;

    public boolean isReady() {
        return ready;
    }

    public int getStartOffset() {
        return startOffset;
    }

    public void load(File f) throws Exception {
        this.file = f;
        this.fileBytes = Files.readAllBytes(f.toPath());
        this.dirty = false;
        parseFromFileBytes();
    }

    public void save() throws Exception {
        if (file == null) throw new IllegalStateException("没有关联的调色板文件，无法保存");
        Files.write(file.toPath(), fileBytes);
        dirty = false;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }

    public int getMaxStartOffset() {
        if (fileBytes == null) return 0;
        int max = fileBytes.length - 32; // 16色 * 2字节
        return Math.max(0, max);
    }

    public void setStartOffset(int offset) {
        if (offset < 0) offset = 0;
        int max = getMaxStartOffset();
        if (offset > max) offset = max;
        startOffset = offset;

        if (fileBytes != null && fileBytes.length > 0) parseFromFileBytes();
    }

    public void setStartOffsetHex(String hex) {
        int off = HexUtil.parseHexToInt(hex, 0);
        setStartOffset(off);
    }

    public Color getColor(int i) {
        return colors[i & 15];
    }

    public int getColorRaw16(int i) {
        return raw16[i & 15];
    }

    /** 兼容旧 QuantizeService */
    public Color[] getColors() {
        if (!ready) return new Color[0];
        Color[] copy = new Color[16];
        System.arraycopy(colors, 0, copy, 0, 16);
        return copy;
    }

    /** ✅ 改调色板颜色（raw16）= 真修改文件 -> dirty=true */
    public void setColorRaw16(int index, int raw) {
        index &= 15;
        raw &= 0x7FFF;

        int old = raw16[index] & 0x7FFF;
        if (old == raw) return;

        raw16[index] = raw;
        colors[index] = fromRaw16Bgr555(raw);

        // 写回 fileBytes
        int bytePos = startOffset + index * 2;
        if (fileBytes != null && bytePos + 1 < fileBytes.length) {
            // little-endian
            fileBytes[bytePos] = (byte) (raw & 0xFF);
            fileBytes[bytePos + 1] = (byte) ((raw >>> 8) & 0xFF);
        }

        dirty = true; // ✅ 真修改
    }

    /** ✅ RGB -> raw16 -> setColorRaw16 */
    public void setColorFromRGB(int index, Color rgb) {
        if (rgb == null) return;
        int r = rgb.getRed();
        int g = rgb.getGreen();
        int b = rgb.getBlue();
        int raw = toRaw16Bgr555(r, g, b);
        setColorRaw16(index, raw);
    }

    public static int toRaw16Bgr555(Color c) {
        return toRaw16Bgr555(c.getRed(), c.getGreen(), c.getBlue());
    }

    /** RGB888 -> BGR555 (bit15忽略) */
    public static int toRaw16Bgr555(int r8, int g8, int b8) {
        int r5 = (r8 * 31 + 127) / 255;
        int g5 = (g8 * 31 + 127) / 255;
        int b5 = (b8 * 31 + 127) / 255;
        return (r5 << 10) | (g5 << 5) | (b5);
    }

    private void parseFromFileBytes() {
        if (fileBytes == null) { ready = false; return; }
        if (startOffset < 0 || startOffset + 32 > fileBytes.length) { ready = false; return; }

        for (int i = 0; i < 16; i++) {
            int p = startOffset + i * 2;
            int lo = fileBytes[p] & 0xFF;
            int hi = fileBytes[p + 1] & 0xFF;
            int v = ((hi << 8) | lo) & 0x7FFF;
            raw16[i] = v;
            colors[i] = fromRaw16Bgr555(v);
        }
        ready = true;
    }

    /** BGR555 -> Color(R,G,B) */
    private static Color fromRaw16Bgr555(int v) {
        int b5 = (v) & 0x1F;
        int g5 = (v >>> 5) & 0x1F;
        int r5 = (v >>> 10) & 0x1F;

        int r = (r5 * 255 + 15) / 31;
        int g = (g5 * 255 + 15) / 31;
        int b = (b5 * 255 + 15) / 31;
        return new Color(r, g, b);
    }
}
