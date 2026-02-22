package util;

import java.awt.*;
import java.util.List;

public class ColorQuantizer {

    public static class Result {
        public final int index;
        public final int distanceSq;
        public Result(int index, int distanceSq) {
            this.index = index;
            this.distanceSq = distanceSq;
        }
    }

    public static Result findNearest(Color src,
                                     List<Color> palette,
                                     int fallbackIndex,
                                     int maxDistance) {
        int bestIdx = fallbackIndex;
        int bestDist = Integer.MAX_VALUE;

        int sr = src.getRed();
        int sg = src.getGreen();
        int sb = src.getBlue();

        for (int i = 0; i < palette.size(); i++) {
            Color p = palette.get(i);
            int dr = sr - p.getRed();
            int dg = sg - p.getGreen();
            int db = sb - p.getBlue();
            int dist = dr * dr + dg * dg + db * db;
            if (dist < bestDist) {
                bestDist = dist;
                bestIdx = i;
            }
        }

        if (bestDist > maxDistance * maxDistance) {
            return new Result(fallbackIndex, bestDist);
        }
        return new Result(bestIdx, bestDist);
    }
}
