package util;

public class HexDump {

    public static String dump(byte[] data, int bytesPerLine) {
        if (data == null) return "";
        return dumpRange(data, 0, data.length, bytesPerLine);
    }

    /** 只 dump 一段：用于大文件避免卡顿 */
    public static String dumpRange(byte[] data, int start, int length, int bytesPerLine) {
        if (data == null) return "";
        bytesPerLine = Math.max(8, bytesPerLine);

        int s = clamp(start, 0, data.length);
        int e = clamp(s + Math.max(0, length), 0, data.length);

        // 对齐到行首
        s = (s / bytesPerLine) * bytesPerLine;

        StringBuilder sb = new StringBuilder();
        sb.append("Offset      ");
        for (int i = 0; i < bytesPerLine; i++) sb.append(String.format("%02X ", i));
        sb.append("   ASCII\n");
        sb.append("--------    ");
        for (int i = 0; i < bytesPerLine; i++) sb.append("---");
        sb.append("   ----------------\n");

        for (int i = s; i < e; i += bytesPerLine) {
            sb.append(String.format("%08X    ", i));

            for (int j = 0; j < bytesPerLine; j++) {
                int k = i + j;
                if (k < e) sb.append(String.format("%02X ", data[k] & 0xFF));
                else sb.append("   ");
            }

            sb.append("   ");

            for (int j = 0; j < bytesPerLine; j++) {
                int k = i + j;
                if (k < e) {
                    int b = data[k] & 0xFF;
                    sb.append((b >= 32 && b <= 126) ? (char) b : '.');
                } else sb.append(' ');
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
