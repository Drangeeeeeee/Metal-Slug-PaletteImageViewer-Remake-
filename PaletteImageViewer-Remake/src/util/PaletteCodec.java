package util;

import java.awt.*;

public class PaletteCodec {

    // BGR555：b:0-4 g:5-9 r:10-14
    public static int encodeBGR555(Color c) {
        int r5 = (c.getRed()   * 31 + 127) / 255;
        int g5 = (c.getGreen() * 31 + 127) / 255;
        int b5 = (c.getBlue()  * 31 + 127) / 255;

        r5 = clamp5(r5);
        g5 = clamp5(g5);
        b5 = clamp5(b5);

        return (r5 << 10) | (g5 << 5) | b5;
    }

    public static Color decodeBGR555(int v15) {
        v15 &= 0x7FFF;
        int b5 =  v15        & 0x1F;
        int g5 = (v15 >> 5)  & 0x1F;
        int r5 = (v15 >> 10) & 0x1F;

        // +15：四舍五入，避免偏暗（你之前问过）
        int r = (r5 * 255 + 15) / 31;
        int g = (g5 * 255 + 15) / 31;
        int b = (b5 * 255 + 15) / 31;

        return new Color(clamp8(r), clamp8(g), clamp8(b));
    }

    public static int readLE16(byte[] buf, int off) {
        int b0 = buf[off] & 0xFF;
        int b1 = buf[off + 1] & 0xFF;
        return (b1 << 8) | b0;
    }

    public static void writeLE16(byte[] buf, int off, int value16) {
        buf[off] = (byte) (value16 & 0xFF);
        buf[off + 1] = (byte) ((value16 >>> 8) & 0xFF);
    }

    private static int clamp5(int v) { return Math.max(0, Math.min(31, v)); }
    private static int clamp8(int v) { return Math.max(0, Math.min(255, v)); }
}
