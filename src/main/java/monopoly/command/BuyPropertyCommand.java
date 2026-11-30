package monopoly.command;

import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/** Покупка свободной недвижимости на текущей клетке. */
public final class BuyPropertyCommand implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.buyProperty();
    }
}
