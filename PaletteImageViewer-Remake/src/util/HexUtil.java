package util;

public class HexUtil {

    /** 解析十六进制字符串为 int。允许：
     *  - "E0" / "00E0"
     *  - "0xE0" / "0XE0"
     *  - 带空格： "E0  "（会 trim）
     * 解析失败返回 fallback。
     */
    public static int parseHexToInt(String s, int fallback) {
        if (s == null) return fallback;
        String t = s.trim();
        if (t.isEmpty()) return fallback;

        // 去掉 0x 前缀
        if (t.startsWith("0x") || t.startsWith("0X")) t = t.substring(2);

        // 只保留前面的连续 hex（防止用户输入 "E0,FF" 之类）
        t = t.replaceAll("[^0-9a-fA-F].*$", "");

        if (t.isEmpty()) return fallback;

        try {
            return Integer.parseInt(t, 16);
        } catch (Exception ex) {
            return fallback;
        }
    }

    /** 格式化为固定宽度大写 hex（不足补0） */
    public static String toHex(int v, int width) {
        String s = Integer.toHexString(v).toUpperCase();
        if (s.length() >= width) return s;
        return "0".repeat(width - s.length()) + s;
    }
}
