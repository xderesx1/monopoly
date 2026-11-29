package monopoly.event;

import monopoly.model.CellType;
import monopoly.model.DiceRoll;
import monopoly.state.TurnPhase;

/** Неизменяемые факты, которые интерфейс может отображать после действия. */
public interface GameEvent {
    record DiceRolled(String playerId, DiceRoll roll) implements GameEvent { }
    record PlayerMoved(String playerId, int from, int to) implements GameEvent { }
    record MoneyChanged(String playerId, int amount, MoneyReason reason) implements GameEvent { }
    record CellResolved(String playerId, int position, CellType type) implements GameEvent { }
    record SentToJail(String playerId, JailReason reason) implements GameEvent { }
    record JailAttemptFailed(String playerId, int attempts) implements GameEvent { }
    record ReleasedFromJail(String playerId) implements GameEvent { }
    record TurnStarted(String playerId) implements GameEvent { }
    record PhaseChanged(TurnPhase from, TurnPhase to) implements GameEvent { }
    record RulePending(String playerId, CellType type) implements GameEvent { }

    enum MoneyReason { PASS_GO, TAX, JAIL_FINE }
    enum JailReason { THREE_DOUBLES, GO_TO_JAIL_CELL }
}
