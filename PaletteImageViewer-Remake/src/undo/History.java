package undo;

import java.util.ArrayDeque;
import java.util.Deque;

public class History {
    private final Deque<Command> undo = new ArrayDeque<>();
    private final Deque<Command> redo = new ArrayDeque<>();

    public void push(Command c) {
        if (c == null) return;
        undo.push(c);
        redo.clear();
        c.redo();
    }

    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }

    public void undo() {
        if (undo.isEmpty()) return;
        Command c = undo.pop();
        c.undo();
        redo.push(c);
    }

    public void redo() {
        if (redo.isEmpty()) return;
        Command c = redo.pop();
        c.redo();
        undo.push(c);
    }

    public void clear() {
        undo.clear();
        redo.clear();
    }
}
