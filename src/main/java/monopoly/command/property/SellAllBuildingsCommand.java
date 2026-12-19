package monopoly.command.property;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;
import monopoly.model.property.ColorGroup;

/**
 * Продаёт все здания своей цветовой группы, включая случай нехватки домов для замены отеля.
 * @param colorGroup цветовая группа
 */
public record SellAllBuildingsCommand(ColorGroup colorGroup) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.sellAllBuildings(colorGroup);
    }
}
