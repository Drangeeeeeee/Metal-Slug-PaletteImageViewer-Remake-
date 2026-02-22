package undo;

public interface Command {
    void redo();
    void undo();
    default String name() { return getClass().getSimpleName(); }
}
