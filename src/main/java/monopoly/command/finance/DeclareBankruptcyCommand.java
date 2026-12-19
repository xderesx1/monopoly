package monopoly.command.finance;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/** Банкротство должника из текущего непогашенного обязательства. */
public final class DeclareBankruptcyCommand implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.declareBankruptcy();
    }
}
