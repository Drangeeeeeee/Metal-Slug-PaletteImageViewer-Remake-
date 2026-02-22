package undo;

import model.PaletteModel;

public class PaletteEditCommand implements Command {

    private final PaletteModel palette;
    private final int index;
    private final int oldRaw16;
    private final int newRaw16;

    public PaletteEditCommand(PaletteModel palette, int index, int oldRaw16, int newRaw16) {
        this.palette = palette;
        this.index = index;
        this.oldRaw16 = oldRaw16;
        this.newRaw16 = newRaw16;
    }

    @Override
    public void redo() {
        palette.setColorRaw16(index, newRaw16);
    }

    @Override
    public void undo() {
        palette.setColorRaw16(index, oldRaw16);
    }

    @Override
    public String name() {
        return "PaletteEdit idx=" + index;
    }
}
