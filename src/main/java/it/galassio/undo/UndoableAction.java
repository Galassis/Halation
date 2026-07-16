package it.galassio.undo;

public interface UndoableAction {
    void undo();

    void redo();
}
