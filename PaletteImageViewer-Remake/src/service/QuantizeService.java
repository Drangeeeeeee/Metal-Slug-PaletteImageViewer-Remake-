package service;

import model.PaletteModel;

import java.awt.Color;

public class QuantizeService {

    public static class Result {
        public final int index;
        public final double dist2;
        public Result(int index, double dist2) {
            this.index = index;
            this.dist2 = dist2;
        }
    }

    /** 在 palette 的 16 色中找最接近的颜色索引（欧氏距离平方） */
    public Result quantize(Color c, PaletteModel palette) {
        Color[] cols = palette.getColors(); // ✅ 现在是 Color[]
        int bestIdx = 0;
        double best = Double.POSITIVE_INFINITY;

        int r = c.getRed();
        int g = c.getGreen();
        int b = c.getBlue();

        for (int i = 0; i < cols.length; i++) {
            Color p = cols[i];
            int dr = r - p.getRed();
            int dg = g - p.getGreen();
            int db = b - p.getBlue();
            double d2 = dr * dr + dg * dg + db * db;
            if (d2 < best) {
                best = d2;
                bestIdx = i;
            }
        }
        return new Result(bestIdx, best);
    }
}
