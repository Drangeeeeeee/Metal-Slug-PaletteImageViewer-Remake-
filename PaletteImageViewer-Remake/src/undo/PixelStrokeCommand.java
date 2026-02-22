package undo;

import model.IndexedImageModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PixelStrokeCommand implements Command {

    public static class PixelDelta {
        public final int x, y;
        public final int oldIdx;
        public int newIdx;

        public PixelDelta(int x, int y, int oldIdx, int newIdx) {
            this.x = x; this.y = y;
            this.oldIdx = oldIdx;
            this.newIdx = newIdx;
        }
    }

    private final IndexedImageModel image;
    private final List<PixelDelta> deltas = new ArrayList<>();
    private final Map<Long, Integer> posToIndex = new HashMap<>();
    private final String name;

    public PixelStrokeCommand(String name, IndexedImageModel image) {
        this.name = name == null ? "Stroke" : name;
        this.image = image;
    }

    private static long key(int x, int y) {
        return (((long) y) << 32) ^ (x & 0xFFFFFFFFL);
    }

    /** 一笔内同像素去重：只更新最终 newIdx，保留第一次 oldIdx */
    public void addDelta(int x, int y, int oldIdx, int newIdx) {
        long k = key(x, y);
        Integer idx = posToIndex.get(k);
        if (idx == null) {
            posToIndex.put(k, deltas.size());
            deltas.add(new PixelDelta(x, y, oldIdx, newIdx));
        } else {
            deltas.get(idx).newIdx = newIdx;
        }
    }

    public boolean isEmpty() { return deltas.isEmpty(); }

    @Override public void redo() {
        for (PixelDelta d : deltas) image.setIndexAt(d.x, d.y, d.newIdx);
    }

    @Override public void undo() {
        for (int i = deltas.size() - 1; i >= 0; i--) {
            PixelDelta d = deltas.get(i);
            image.setIndexAt(d.x, d.y, d.oldIdx);
        }
    }

    @Override public String name() { return name; }
}
