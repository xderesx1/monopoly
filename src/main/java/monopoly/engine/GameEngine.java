package monopoly.engine;

import java.util.List;
import java.util.Objects;
import monopoly.command.GameCommand;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.state.TurnContext;

/** Движок партии. Изменяемый контекст доступен только внутренним состояниям. */
public final class GameEngine {
    private final TurnContext context;

    /** Создаёт новую партию с заданным seed и порядком игроков. */
    public GameEngine(List<Player> players, long seed) {
        context = new TurnContext(new GameState(players), seed);
    }

    /** Передаёт выполнение объекту команды без проверки её конкретного класса. */
    public ActionResult execute(GameCommand command) {
        return Objects.requireNonNull(command, "Команда обязательна").execute(this);
    }

    /** Возвращает неизменяемый снимок, не раскрывая генератор и рабочий контекст. */
    public GameSnapshot getSnapshot() {
        return context.snapshot();
    }

    /** Выполняет бросок, если текущее состояние разрешает это действие. */
    public ActionResult rollDice() {
        context.beginAction();
        context.getState().rollDice(context);
        return context.result();
    }

    /** Передаёт ход следующему игроку, если текущее состояние разрешает завершение. */
    public ActionResult endTurn() {
        context.beginAction();
        context.getState().endTurn(context);
        return context.result();
    }
}
