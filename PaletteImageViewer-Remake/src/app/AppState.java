package app;

public class AppState {

    public enum Tool { BRUSH, ERASER, TRANSFORM }

    private Tool tool = Tool.BRUSH;

    private int zoom = 6;
    private int imageWidth = 16;

    private int selectedIndex = 1;          // 画笔颜色索引 0..15
    private int brushSize = 1;              // 笔刷尺寸：1=单像素，2=2x2，3=3x3...
    private boolean index0Transparent = false;

    private boolean showOverlayOriginal = false;

    public Tool getTool() { return tool; }
    public void setTool(Tool t) { tool = t; }

    public int getZoom() { return zoom; }
    public void setZoom(int z) { zoom = Math.max(1, Math.min(64, z)); }

    public int getImageWidth() { return imageWidth; }
    public void setImageWidth(int w) { imageWidth = Math.max(1, Math.min(8192, w)); }

    public int getSelectedIndex() { return selectedIndex; }
    public void setSelectedIndex(int idx) { selectedIndex = Math.max(0, Math.min(15, idx)); }

    public int getBrushSize() { return brushSize; }
    public void setBrushSize(int s) { brushSize = Math.max(1, Math.min(64, s)); }

    public boolean isIndex0Transparent() { return index0Transparent; }
    public void setIndex0Transparent(boolean b) { index0Transparent = b; }

    public boolean isShowOverlayOriginal() { return showOverlayOriginal; }
    public void setShowOverlayOriginal(boolean b) { showOverlayOriginal = b; }
}
