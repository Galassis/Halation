package it.galassio.undo;

import java.util.ArrayDeque;
import java.util.Deque;

public final class UndoManager {
    private final Deque<UndoableAction> undoStack = new ArrayDeque<>();
    private final Deque<UndoableAction> redoStack = new ArrayDeque<>();

    public void run(UndoableAction action) {
        action.redo();
        record(action);
    }

    public void record(UndoableAction action) {
        undoStack.push(action);
        redoStack.clear();
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }

    public void undo() {
        if (undoStack.isEmpty()) {
            return;
        }
        UndoableAction action = undoStack.pop();
        action.undo();
        redoStack.push(action);
    }

    public void redo() {
        if (redoStack.isEmpty()) {
            return;
        }
        UndoableAction action = redoStack.pop();
        action.redo();
        undoStack.push(action);
    }
}
