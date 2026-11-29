package monopoly.engine;

/** Действие запрещено текущим состоянием хода. */
public final class InvalidCommandException extends IllegalStateException {
    public InvalidCommandException(String message) {
        super(message);
    }
}
