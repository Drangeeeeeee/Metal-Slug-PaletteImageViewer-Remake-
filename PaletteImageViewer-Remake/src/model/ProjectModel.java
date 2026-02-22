package model;

public class ProjectModel {

    public final IndexedImageModel image;
    public final PaletteModel palette;
    public final OverlayImageModel overlay;

    private Runnable onChange = () -> {};

    public ProjectModel(IndexedImageModel img, PaletteModel pal, OverlayImageModel ov) {
        image = img;
        palette = pal;
        overlay = ov;
    }

    public boolean readyForDraw() {
        return image.isReady() && palette.isReady();
    }

    public void setOnChange(Runnable r) {
        onChange = (r == null) ? (() -> {}) : r;
    }

    public void changed() {
        onChange.run();
    }
}
