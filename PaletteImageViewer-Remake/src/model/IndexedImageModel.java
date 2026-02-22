package model;

import java.io.File;
import java.nio.file.Files;

public class IndexedImageModel {

    private byte[] bytes = new byte[0];
    private File file;
    private int width = 16;

    // ✅ dirty
    private boolean dirty = false;

    public boolean isReady() {
        return bytes != null && bytes.length > 0;
    }

    public byte[] getBytes() {
        return bytes;
    }

    public int getWidth() {
        return width;
    }

    public void setWidth(int w) {
        if (w <= 0) w = 1;
        this.width = w;
    }

    public int getHeight() {
        if (!isReady()) return 0;
        int totalPixels = bytes.length * 2; // 4bpp: 1 byte = 2 pixels
        return (totalPixels + width - 1) / width;
    }

    public void load(File f) throws Exception {
        this.file = f;
        this.bytes = Files.readAllBytes(f.toPath());
        this.dirty = false; // ✅ 新文件加载后是干净的
    }

    public void save() throws Exception {
        if (file == null) throw new IllegalStateException("没有关联的文件，无法保存");
        Files.write(file.toPath(), bytes);
        this.dirty = false; // ✅ 保存后清 dirty
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }

    /** 4bpp 获取像素索引（0..15） */
    public int getIndexAt(int x, int y) {
        int idx = y * width + x;
        int byteIndex = idx / 2;
        if (byteIndex < 0 || byteIndex >= bytes.length) return 0;

        int b = bytes[byteIndex] & 0xFF;
        if ((idx & 1) == 0) return (b & 0x0F);
        else return ((b >> 4) & 0x0F);
    }

    /** 4bpp 写像素索引（0..15） -> ✅ 会置 dirty */
    public void setIndexAt(int x, int y, int value) {
        value &= 0x0F;

        int idx = y * width + x;
        int byteIndex = idx / 2;
        if (byteIndex < 0 || byteIndex >= bytes.length) return;

        int old = bytes[byteIndex] & 0xFF;
        int now;
        if ((idx & 1) == 0) {
            now = (old & 0xF0) | value;
        } else {
            now = (old & 0x0F) | (value << 4);
        }

        if (now != old) {
            bytes[byteIndex] = (byte) now;
            dirty = true; // ✅ 只要真的发生变化，才置 dirty
        }
    }
}
