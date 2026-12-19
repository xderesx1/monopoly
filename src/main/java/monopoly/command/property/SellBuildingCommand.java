package monopoly.command.property;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/**
 * Продаёт одну ступень застройки своей улицы.
 * @param propertyIndex индекс недвижимости
 */
public record SellBuildingCommand(int propertyIndex) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.sellBuilding(propertyIndex);
    }
}
