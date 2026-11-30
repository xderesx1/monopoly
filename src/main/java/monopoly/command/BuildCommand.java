package monopoly.command;

import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/**
 * Строит следующий дом или отель на своей улице.
 * @param propertyIndex индекс недвижимости
 */
public record BuildCommand(int propertyIndex) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.build(propertyIndex);
    }
}
