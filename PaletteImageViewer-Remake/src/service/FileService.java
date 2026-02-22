package service;

import javax.swing.*;
import java.io.File;

public class FileService {

    private File defaultDir;

    public FileService(String preferredDefaultDir) {
        // 优先使用你提供的路径（存在才用）
        if (preferredDefaultDir != null) {
            File f = new File(preferredDefaultDir);
            if (f.exists() && f.isDirectory()) defaultDir = f;
        }
        if (defaultDir == null) {
            defaultDir = new File(System.getProperty("user.home"));
        }
    }

    public void setDefaultDir(File dir) {
        if (dir != null && dir.exists() && dir.isDirectory()) defaultDir = dir;
    }

    public File getDefaultDir() {
        return defaultDir;
    }

    public File chooseOpenFile(JFrame parent, String title) {
        JFileChooser chooser = new JFileChooser(defaultDir);
        if (title != null) chooser.setDialogTitle(title);
        if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
            File f = chooser.getSelectedFile();
            if (f != null) setDefaultDir(f.getParentFile());
            return f;
        }
        return null;
    }

    public File chooseSaveFile(JFrame parent, String title) {
        JFileChooser chooser = new JFileChooser(defaultDir);
        if (title != null) chooser.setDialogTitle(title);
        if (chooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
            File f = chooser.getSelectedFile();
            if (f != null) setDefaultDir(f.getParentFile());
            return f;
        }
        return null;
    }
}
