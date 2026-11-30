package monopoly.command;

import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/** Отказ от покупки с передачей недвижимости на будущий аукцион. */
public final class DeclinePurchaseCommand implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.declinePurchase();
    }
}
