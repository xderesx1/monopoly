package monopoly.command.finance;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/**
 * Сохранение полученного залога с выплатой 10% процентов банку.
 * @param propertyIndex первый объект в очереди решений
 */
public record KeepInheritedMortgageCommand(int propertyIndex) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.keepInheritedMortgage(propertyIndex);
    }
}
