package monopoly.command.finance;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/**
 * Выкупает свою недвижимость из залога.
 * @param propertyIndex индекс недвижимости
 */
public record RedeemMortgageCommand(int propertyIndex) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.redeemMortgage(propertyIndex);
    }
}
