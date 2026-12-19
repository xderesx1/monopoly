package monopoly.command.turn;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/** Добровольная выплата штрафа за выход из тюрьмы до броска кубиков. */
public final class PayJailFineCommand implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.payJailFine();
    }
}
