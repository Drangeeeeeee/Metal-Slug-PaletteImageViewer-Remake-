package undo;

import model.IndexedImageModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 一次 Apply Overlay 的撤销单元（整块撤销） */
public class OverlayApplyCommand implements Command {

    public static class PixelDelta {
        public final int x, y;
        public final int oldIdx;
        public final int newIdx;
        public PixelDelta(int x, int y, int oldIdx, int newIdx) {
            this.x = x; this.y = y;
            this.oldIdx = oldIdx; this.newIdx = newIdx;
        }
    }

    private final IndexedImageModel image;
    private final List<PixelDelta> deltas = new ArrayList<>();
    private final Map<Long, Integer> dedup = new HashMap<>();

    public OverlayApplyCommand(IndexedImageModel image) {
        this.image = image;
    }

    private static long key(int x, int y) {
        return (((long) y) << 32) ^ (x & 0xFFFFFFFFL);
    }

    public void addDelta(int x, int y, int oldIdx, int newIdx) {
        long k = key(x, y);
        if (dedup.containsKey(k)) return; // overlay apply 不需要多次写同一像素
        dedup.put(k, 1);
        deltas.add(new PixelDelta(x, y, oldIdx, newIdx));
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

    @Override public String name() { return "ApplyOverlay"; }
}
