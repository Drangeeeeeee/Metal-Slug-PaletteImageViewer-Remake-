package ui;

import javax.swing.*;
import java.awt.*;

public class PaletteHexEditor {

    public static Integer show(Component parent, int oldRaw16) {
        String init = String.format("%04X", oldRaw16 & 0x7FFF);

        String input = JOptionPane.showInputDialog(
                parent,
                "输入 16-bit 颜色值（BGR555 / hex，例如 1CC1 或 0x1CC1）",
                init
        );

        if (input == null) return null;

        input = input.trim().toLowerCase();
        if (input.startsWith("0x")) input = input.substring(2);

        try {
            int v = Integer.parseInt(input, 16) & 0x7FFF;
            return v;
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(parent, "无效的十六进制数");
            return null;
        }
    }
}
