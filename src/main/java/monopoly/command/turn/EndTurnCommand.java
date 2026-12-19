package monopoly.command.turn;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/** Команда завершения хода текущим игроком. */
public final class EndTurnCommand implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.endTurn();
    }
}
