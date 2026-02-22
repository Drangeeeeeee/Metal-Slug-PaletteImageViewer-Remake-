package undo;

import java.util.ArrayList;
import java.util.List;

public class CompositeCommand implements Command {
    private final String name;
    private final List<Command> list = new ArrayList<>();

    public CompositeCommand(String name) {
        this.name = name == null ? "Composite" : name;
    }

    public void add(Command c) {
        if (c != null) list.add(c);
    }

    public boolean isEmpty() {
        return list.isEmpty();
    }

    @Override
    public void redo() {
        for (Command c : list) c.redo();
    }

    @Override
    public void undo() {
        for (int i = list.size() - 1; i >= 0; i--) list.get(i).undo();
    }

    @Override
    public String name() {
        return name;
    }
}
