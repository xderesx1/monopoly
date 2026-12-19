package monopoly.command.turn;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/** Команда броска кубиков текущим игроком. */
public final class RollDiceCommand implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.rollDice();
    }
}
