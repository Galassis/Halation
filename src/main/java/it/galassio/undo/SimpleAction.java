package it.galassio.undo;

public final class SimpleAction implements UndoableAction {
    private final Runnable undo;
    private final Runnable redo;

    public SimpleAction(Runnable undo, Runnable redo) {
        this.undo = undo;
        this.redo = redo;
    }

    @Override
    public void undo() {
        undo.run();
    }

    @Override
    public void redo() {
        redo.run();
    }
}
